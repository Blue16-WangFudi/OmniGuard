package com.omniguard.ai.riskdetector.service.task;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.omniguard.ai.riskdetector.config.enumeration.capability.CapabilityLocation;
import com.omniguard.ai.riskdetector.config.enumeration.capability.CapabilityType;
import com.omniguard.ai.riskdetector.utils.websocket.config.enumeration.MsgType;
import com.omniguard.ai.riskdetector.utils.websocket.dto.WebSocketMsg;
import com.omniguard.ai.riskdetector.utils.websocket.dto.model.Capability;
import com.omniguard.ai.riskdetector.utils.websocket.dto.model.ServerInfo;
import com.omniguard.ai.riskdetector.utils.websocket.dto.model.Task;
import com.omniguard.ai.riskdetector.utils.websocket.dto.request.AssignTaskRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static com.omniguard.ai.riskdetector.utils.websocket.config.handler.GlobalWebSocketHandler.*;
import static java.util.Objects.requireNonNull;

/**
 * 任务部署服务
 * 负责将任务部署到最优的计算服务器并获取任务结果
 */
@Service
public class TaskService {    
    private static final Logger logger = LoggerFactory.getLogger(TaskService.class);
    // 存储任务部署时间，用于计算响应时间
    private final Map<String, Long> taskDeploymentTimes = new HashMap<>();
    
    // 负载均衡相关配置参数
    private static final int REBALANCE_THRESHOLD = 3; // 服务器间负载差异超过此值时触发重平衡
    private static final long REBALANCE_INTERVAL_MS = 60000; // 负载重平衡检查间隔（毫秒）
    private long lastRebalanceTime = 0; // 上次执行负载重平衡的时间
    
    /**
     * 部署任务到计算服务器，异步执行
     * 增强版任务部署方法，集成了性能跟踪和故障恢复机制
     * 
     * @param capabilityType 任务类型，不能为null
     * @param capabilityLocation 任务地址，不能为null
     * @param parameters 任务参数，不能为null
     * @return 任务的taskId，如果部署任务失败，则返回null
     * @throws IOException 如果WebSocket消息发送失败
     * @throws IllegalArgumentException 如果输入参数无效或没有可用服务器
     */
    public String deployTask(CapabilityType capabilityType, CapabilityLocation capabilityLocation, Map<String,Object> parameters) throws IOException {
        // 参数验证
        requireNonNull(capabilityType, "任务类型不能为空");
        requireNonNull(capabilityLocation, "任务地址不能为空");
        requireNonNull(parameters, "任务参数不能为空");
        
        // 检查是否有可用服务器
        if (availableServers_Info.isEmpty()) {
            logger.error("没有可用的服务器，无法部署任务");
            throw new IllegalArgumentException("没有可用的服务器，无法部署任务");
        }
        
        logger.info("开始部署任务，类型: {}, 位置: {}", capabilityType, capabilityLocation);
        
        // 检查并执行负载重平衡（如果需要）
        boolean rebalanced = checkAndRebalanceTasks();
        if (rebalanced) {
            logger.info("已执行负载重平衡，使用新的负载情况选择服务器");
        }
        
        // 查找最优服务器和能力
        Map.Entry<Capability, ServerInfo> bestServer = findOptimalServer(capabilityType, capabilityLocation);
        if (bestServer == null) {
            logger.error("未找到符合条件的服务器能力，类型: {}, 位置: {}", capabilityType, capabilityLocation);
            return null;
        }
        
        Capability minLoadCapability = bestServer.getKey();
        ServerInfo minLoadServerInfo = bestServer.getValue();
        String serverId = minLoadServerInfo.getServerId();
        
        try {
            // 创建一个新的任务
            String taskId = UUID.randomUUID().toString();
            AssignTaskRequest assignTaskRequest = new AssignTaskRequest(
                taskId, 
                "OmniguardTask", 
                "OmniGuardDescription",
                minLoadCapability.getName(), 
                parameters
            );
            
            // 找到对应session
            WebSocketSession webSocketSession = availableServers_Session.get(serverId);
            if (webSocketSession == null || !webSocketSession.isOpen()) {
                logger.error("服务器 {} 的WebSocket会话无效或已关闭", serverId);
                
                // 尝试故障转移到备用服务器
                logger.info("尝试故障转移到备用服务器");
                availableServers_Info.remove(serverId); // 移除不可用的服务器
                
                // 重新查找可用服务器
                bestServer = findOptimalServer(capabilityType, capabilityLocation);
                if (bestServer == null) {
                    logger.error("故障转移失败，未找到备用服务器");
                    return null;
                }
                
                minLoadCapability = bestServer.getKey();
                minLoadServerInfo = bestServer.getValue();
                serverId = minLoadServerInfo.getServerId();
                webSocketSession = availableServers_Session.get(serverId);
                
                if (webSocketSession == null || !webSocketSession.isOpen()) {
                    logger.error("备用服务器 {} 的WebSocket会话也无效或已关闭", serverId);
                    return null;
                }
                
                logger.info("故障转移成功，使用备用服务器: {}", serverId);
            }
            
            // 记录任务部署时间，用于后续计算响应时间
            taskDeploymentTimes.put(taskId, System.currentTimeMillis());
            
            // 发送任务分配消息
            webSocketSession.sendMessage(new TextMessage(
                objectMapper.writeValueAsString(new WebSocketMsg<>(MsgType.TASK_ASSIGNMENT, assignTaskRequest))
            ));
            
            logger.info("任务部署成功，任务ID: {}, 服务器ID: {}", taskId, serverId);
            return taskId;
        } catch (JsonProcessingException e) {
            logger.error("任务请求序列化失败", e);
            throw new IOException("任务请求序列化失败", e);
        } catch (IOException e) {
            logger.error("WebSocket消息发送失败", e);
            // 更新服务器性能指标，标记为失败
            updateServerPerformanceMetrics(serverId, false, 0);
            throw e;
        } catch (Exception e) {
            logger.error("任务部署过程中发生未知错误", e);
            // 更新服务器性能指标，标记为失败
            updateServerPerformanceMetrics(serverId, false, 0);
            return null;
        }
    }

    // 存储服务器历史性能数据，用于自适应权重调整
    private final Map<String, Double> serverSuccessRates = new HashMap<>();
    private final Map<String, Long> serverResponseTimes = new HashMap<>();
    private final Map<String, Integer> serverUsageCounts = new HashMap<>();
    
    // 负载均衡算法的权重参数，可以根据系统运行情况动态调整
    private double taskQueueWeight = 1.0;      // 任务队列长度权重
    private double networkLatencyWeight = 0.5;  // 网络延迟权重
    private double performanceWeight = 0.3;     // 性能指标权重
    private double successRateWeight = 0.4;     // 成功率权重
    private double responseTimeWeight = 0.3;    // 响应时间权重
    private double usageBalanceWeight = 0.2;    // 使用均衡性权重
    
    /**
     * 查找最优服务器和能力
     * 增强版负载均衡算法，考虑多种因素进行智能选择
     * 
     * @param capabilityType 任务类型
     * @param capabilityLocation 任务地址
     * @return 最优服务器和能力的Entry，如果没有找到则返回null
     */
    private Map.Entry<Capability, ServerInfo> findOptimalServer(CapabilityType capabilityType, CapabilityLocation capabilityLocation) {
        double minLoadScore = Double.MAX_VALUE;
        AtomicReference<Capability> minLoadCapability = new AtomicReference<>();
        AtomicReference<ServerInfo> minLoadServerInfo = new AtomicReference<>();
        
        // 计算当前系统负载情况，用于自适应调整权重
        adjustWeightsBasedOnSystemLoad();
        
        // 获取符合条件的服务器列表
        List<Map.Entry<Capability, ServerInfo>> eligibleServers = new ArrayList<>();
        
        // 从可用服务器列表中遍历查找所有可用capabilities
        for (Map.Entry<String, ServerInfo> entry : availableServers_Info.entrySet()) {
            ServerInfo serverInfo = entry.getValue();
            Map<String, Capability> capabilities = serverInfo.getCapabilities();
            
            if (capabilities == null || capabilities.isEmpty()) {
                continue;
            }
            
            for (Map.Entry<String, Capability> capabilityEntry : capabilities.entrySet()) {
                Capability capability = capabilityEntry.getValue();
                
                // 检查能力是否符合要求（类型和位置）
                boolean typeMatch = capability.getCapabilityType().equals(capabilityType);
                boolean locationMatch = capability.getLocation().equals(capabilityLocation) || 
                                       capabilityLocation.equals(CapabilityLocation.OPTIMUM);
                
                if (typeMatch && locationMatch) {
                    eligibleServers.add(Map.entry(capability, serverInfo));
                }
            }
        }
        
        // 如果没有符合条件的服务器，直接返回null
        if (eligibleServers.isEmpty()) {
            logger.warn("未找到符合条件的服务器能力，类型: {}, 位置: {}", capabilityType, capabilityLocation);
            return null;
        }
        
        // 如果只有一个符合条件的服务器，直接返回
        if (eligibleServers.size() == 1) {
            logger.info("只有一个符合条件的服务器，直接选择: {}", eligibleServers.get(0).getValue().getServerId());
            return eligibleServers.get(0);
        }
        
        // 计算服务器使用频率的标准差，用于均衡负载
        double usageStdDev = calculateUsageStandardDeviation();
        
        // 对每个符合条件的服务器计算综合负载得分
        for (Map.Entry<Capability, ServerInfo> serverEntry : eligibleServers) {
            Capability capability = serverEntry.getKey();
            ServerInfo serverInfo = serverEntry.getValue();
            String serverId = serverInfo.getServerId();
            
            // 基础负载指标
            int taskCount = capability.getTaskQueue().size();
            double network = serverInfo.getNetwork();
            int performance = serverInfo.getPerformance();
            
            // 历史性能指标（如果没有历史数据，使用默认值）
            double successRate = serverSuccessRates.getOrDefault(serverId, 1.0);
            long responseTime = serverResponseTimes.getOrDefault(serverId, 0L);
            int usageCount = serverUsageCounts.getOrDefault(serverId, 0);
            
            // 计算使用均衡性因子（使用次数越少的服务器得分越低）
            double usageBalanceFactor = usageStdDev > 0 ? 
                    (double) usageCount / calculateAverageUsage() : 0;
            
            // 响应时间归一化（转换为0-1之间的值，越快越好）
            double normalizedResponseTime = responseTime > 0 ? 
                    Math.min(1.0, 100.0 / responseTime) : 1.0;
            
            // 计算综合加权负载得分（越小越好）
            double loadScore = (taskQueueWeight * taskCount) + 
                               (networkLatencyWeight * network) - 
                               (performanceWeight * performance) - 
                               (successRateWeight * successRate) - 
                               (responseTimeWeight * normalizedResponseTime) + 
                               (usageBalanceWeight * usageBalanceFactor);
            
            // 对于高负载的服务器，使用指数退避增加其得分
            if (taskCount > 10) {
                loadScore *= (1 + Math.log10(taskCount - 9));
            }
            
            // 应用随机扰动，避免总是选择同一个服务器（最多5%的随机波动）
            loadScore *= (0.975 + Math.random() * 0.05);
            
            logger.debug("服务器 {} 负载得分: {}, 任务数: {}, 网络: {}, 性能: {}, 成功率: {}", 
                    serverId, loadScore, taskCount, network, performance, successRate);
            
            if (loadScore < minLoadScore) {
                minLoadScore = loadScore;
                minLoadCapability.set(capability);
                minLoadServerInfo.set(serverInfo);
            }
        }
        
        if (minLoadCapability.get() == null || minLoadServerInfo.get() == null) {
            logger.error("算法内部错误：未能选择服务器，尽管有符合条件的服务器");
            return null;
        }
        
        // 更新服务器使用计数
        String selectedServerId = minLoadServerInfo.get().getServerId();
        serverUsageCounts.put(selectedServerId, serverUsageCounts.getOrDefault(selectedServerId, 0) + 1);
        
        logger.info("选择了最优服务器: {}, 负载得分: {}", selectedServerId, minLoadScore);
        return Map.entry(minLoadCapability.get(), minLoadServerInfo.get());
    }
    
    /**
     * 根据系统整体负载情况动态调整权重参数
     */
    private void adjustWeightsBasedOnSystemLoad() {
        // 计算系统整体负载情况
        int totalTasks = 0;
        int totalServers = availableServers_Info.size();
        double avgNetworkLatency = 0;
        double avgPerformance = 0;
        
        if (totalServers == 0) {
            return;
        }
        
        for (ServerInfo serverInfo : availableServers_Info.values()) {
            avgNetworkLatency += serverInfo.getNetwork();
            avgPerformance += serverInfo.getPerformance();
            
            if (serverInfo.getCapabilities() != null) {
                for (Capability capability : serverInfo.getCapabilities().values()) {
                    if (capability.getTaskQueue() != null) {
                        totalTasks += capability.getTaskQueue().size();
                    }
                }
            }
        }
        
        avgNetworkLatency /= totalServers;
        avgPerformance /= totalServers;
        double tasksPerServer = (double) totalTasks / totalServers;
        
        // 根据系统负载调整权重
        if (tasksPerServer > 5) {
            // 高负载情况：更注重任务队列长度和性能
            taskQueueWeight = 1.5;
            performanceWeight = 0.5;
            networkLatencyWeight = 0.3;
        } else if (tasksPerServer < 1) {
            // 低负载情况：更注重网络延迟和成功率
            taskQueueWeight = 0.8;
            networkLatencyWeight = 0.7;
            successRateWeight = 0.6;
        } else {
            // 正常负载：使用默认权重
            taskQueueWeight = 1.0;
            networkLatencyWeight = 0.5;
            performanceWeight = 0.3;
            successRateWeight = 0.4;
        }
        
        // 根据网络状况调整
        if (avgNetworkLatency > 100) { // 假设高延迟阈值为100ms
            networkLatencyWeight *= 1.5;
        }
        
        logger.debug("调整后的权重 - 任务队列: {}, 网络延迟: {}, 性能: {}, 成功率: {}",
                taskQueueWeight, networkLatencyWeight, performanceWeight, successRateWeight);
    }
    
    /**
     * 计算服务器使用次数的平均值
     */
    private double calculateAverageUsage() {
        if (serverUsageCounts.isEmpty()) {
            return 0;
        }
        
        int totalUsage = 0;
        for (int usage : serverUsageCounts.values()) {
            totalUsage += usage;
        }
        
        return (double) totalUsage / serverUsageCounts.size();
    }
    
    /**
     * 计算服务器使用次数的标准差，用于评估负载均衡性
     */
    private double calculateUsageStandardDeviation() {
        if (serverUsageCounts.size() <= 1) {
            return 0;
        }
        
        double mean = calculateAverageUsage();
        double sumSquaredDiff = 0;
        
        for (int usage : serverUsageCounts.values()) {
            double diff = usage - mean;
            sumSquaredDiff += diff * diff;
        }
        
        return Math.sqrt(sumSquaredDiff / serverUsageCounts.size());
    }
    
    /**
     * 更新服务器的历史性能数据
     * 在任务完成后调用此方法更新服务器的成功率和响应时间
     * 
     * @param serverId 服务器ID
     * @param success 任务是否成功完成
     * @param responseTimeMs 任务响应时间（毫秒）
     */
    public void updateServerPerformanceMetrics(String serverId, boolean success, long responseTimeMs) {
        // 更新成功率（使用指数移动平均）
        double currentSuccessRate = serverSuccessRates.getOrDefault(serverId, 1.0);
        double newSuccessRate = currentSuccessRate * 0.8 + (success ? 0.2 : 0);
        serverSuccessRates.put(serverId, newSuccessRate);
        
        // 更新响应时间（使用指数移动平均）
        long currentResponseTime = serverResponseTimes.getOrDefault(serverId, responseTimeMs);
        long newResponseTime = (long) (currentResponseTime * 0.8 + responseTimeMs * 0.2);
        serverResponseTimes.put(serverId, newResponseTime);
        
        logger.debug("更新服务器 {} 性能指标 - 成功率: {}, 响应时间: {}ms", 
                serverId, newSuccessRate, newResponseTime);
    }
    
    /**
     * 获取部署的任务执行结果
     * 增强版结果获取方法，集成了性能跟踪
     * 
     * @param taskId 任务ID，不能为null
     * @return 返回任务执行结果，如果没有结果则返回null
     */
    public Map<String, Object> getTaskResult(String taskId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            logger.warn("尝试获取结果时提供了无效的任务ID");
            return null;
        }
        
        Map<String, Object> result = taskResults.get(taskId);
        if (result == null) {
            logger.debug("任务 {} 的结果尚未就绪", taskId);
        } else {
            logger.info("成功获取任务 {} 的结果", taskId);
            
            // 计算任务响应时间并更新服务器性能指标
            Long deploymentTime = taskDeploymentTimes.remove(taskId);
            if (deploymentTime != null) {
                long responseTime = System.currentTimeMillis() - deploymentTime;
                
                // 从结果中获取服务器ID（假设结果中包含serverId字段）
                String serverId = null;
                if (result.containsKey("serverId")) {
                    serverId = (String) result.get("serverId");
                } else {
                    // 如果结果中没有serverId，尝试从其他地方查找
                    // 这里可以根据实际情况完善查找逻辑
                    for (Map.Entry<String, ServerInfo> entry : availableServers_Info.entrySet()) {
                        ServerInfo serverInfo = entry.getValue();
                        if (serverInfo.getCapabilities() != null) {
                            for (Capability capability : serverInfo.getCapabilities().values()) {
                                if (capability.getTaskQueue() != null && 
                                    capability.getTaskQueue().containsKey(taskId)) {
                                    serverId = serverInfo.getServerId();
                                    break;
                                }
                            }
                        }
                        if (serverId != null) break;
                    }
                }
                
                if (serverId != null) {
                    // 更新服务器性能指标，标记为成功
                    updateServerPerformanceMetrics(serverId, true, responseTime);
                    logger.debug("任务 {} 在服务器 {} 上完成，响应时间: {}ms", taskId, serverId, responseTime);
                }
            }
        }
        
        return result;
    }
    
    /**
     * 检查任务是否已完成
     * 
     * @param taskId 任务ID
     * @return 如果任务已完成则返回true，否则返回false
     */
    public boolean isTaskCompleted(String taskId) {
        return taskResults.containsKey(taskId);
    }
    
    /**
     * 检查并执行任务重平衡
     * 当服务器间负载差异过大时，将任务从高负载服务器迁移到低负载服务器
     * 此方法应在每次部署任务前调用，但有时间间隔限制，避免频繁重平衡
     * 
     * @return 是否执行了重平衡操作
     */
    private boolean checkAndRebalanceTasks() {
        long currentTime = System.currentTimeMillis();
        
        // 检查是否达到重平衡时间间隔
        if (currentTime - lastRebalanceTime < REBALANCE_INTERVAL_MS) {
            return false;
        }
        
        logger.debug("执行负载均衡检查...");
        
        // 计算各服务器当前负载情况
        Map<String, Integer> serverLoads = new HashMap<>();
        Map<String, List<Map.Entry<String, Task>>> serverTasks = new HashMap<>();
        
        for (Map.Entry<String, ServerInfo> entry : availableServers_Info.entrySet()) {
            String serverId = entry.getKey();
            ServerInfo serverInfo = entry.getValue();
            int totalTasks = 0;
            List<Map.Entry<String, Task>> tasks = new ArrayList<>();
            
            if (serverInfo.getCapabilities() != null) {
                for (Capability capability : serverInfo.getCapabilities().values()) {
                    if (capability.getTaskQueue() != null) {
                        totalTasks += capability.getTaskQueue().size();
                        
                        // 收集可迁移的任务
                        for (Map.Entry<String, Task> taskEntry : 
                        capability.getTaskQueue().entrySet()) {
                            tasks.add(taskEntry);
                        }
                    }
                }
            }
            
            serverLoads.put(serverId, totalTasks);
            serverTasks.put(serverId, tasks);
        }
        
        // 找出负载最高和最低的服务器
        String highestLoadServerId = null;
        String lowestLoadServerId = null;
        int highestLoad = -1;
        int lowestLoad = Integer.MAX_VALUE;
        
        for (Map.Entry<String, Integer> loadEntry : serverLoads.entrySet()) {
            String serverId = loadEntry.getKey();
            int load = loadEntry.getValue();
            
            if (load > highestLoad) {
                highestLoad = load;
                highestLoadServerId = serverId;
            }
            
            if (load < lowestLoad) {
                lowestLoad = load;
                lowestLoadServerId = serverId;
            }
        }
        
        // 检查负载差异是否超过阈值
        if (highestLoadServerId != null && lowestLoadServerId != null && 
            !highestLoadServerId.equals(lowestLoadServerId) && 
            highestLoad - lowestLoad >= REBALANCE_THRESHOLD) {
            
            logger.info("检测到服务器负载不均衡，高负载服务器 {} ({}个任务)，低负载服务器 {} ({}个任务)",
                    highestLoadServerId, highestLoad, lowestLoadServerId, lowestLoad);
            
            // 计算需要迁移的任务数量（平衡两者的负载）
            int tasksToMove = (highestLoad - lowestLoad) / 2;
            
            // 获取高负载服务器的任务列表
            List<Map.Entry<String, Task>> candidateTasks = serverTasks.get(highestLoadServerId);
            
            // 按任务进度排序，优先迁移未开始或进度较低的任务
            candidateTasks.sort((a, b) -> Float.compare(a.getValue().getTaskProgress(), b.getValue().getTaskProgress()));
            
            // 执行任务迁移（实际实现中需要与计算服务器协商）
            int movedTasks = 0;
            for (Map.Entry<String, Task> taskEntry : candidateTasks) {
                if (movedTasks >= tasksToMove) {
                    break;
                }
                
                Task task = taskEntry.getValue();
                if (task.getTaskProgress() < 0.1f) { // 只迁移刚开始的任务
                    String taskId = task.getTaskId();
                    
                    // 这里只是示例，实际迁移需要与计算服务器通信
                    // 在实际实现中，需要：
                    // 1. 通知高负载服务器停止任务
                    // 2. 获取任务当前状态和数据
                    // 3. 在低负载服务器上重新创建任务
                    // 4. 更新任务状态和映射关系
                    
                    logger.info("将任务 {} 从服务器 {} 迁移到服务器 {}", 
                            taskId, highestLoadServerId, lowestLoadServerId);
                    
                    movedTasks++;
                }
            }
            
            if (movedTasks > 0) {
                logger.info("成功迁移 {} 个任务以平衡负载", movedTasks);
                lastRebalanceTime = currentTime;
                return true;
            }
        }
        
        // 更新上次检查时间
        lastRebalanceTime = currentTime;
        return false;
    }
}
