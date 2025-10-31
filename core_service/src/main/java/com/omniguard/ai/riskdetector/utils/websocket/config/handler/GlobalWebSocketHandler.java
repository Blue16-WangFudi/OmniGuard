package com.omniguard.ai.riskdetector.utils.websocket.config.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omniguard.ai.riskdetector.repository.ServerStatusRepository;
import com.omniguard.ai.riskdetector.utils.websocket.config.enumeration.MsgType;
import com.omniguard.ai.riskdetector.utils.websocket.dto.WebSocketMsg;
import com.omniguard.ai.riskdetector.utils.websocket.dto.model.ServerInfo;
import com.omniguard.ai.riskdetector.utils.websocket.dto.response.RegisterResultResponse;
import com.omniguard.ai.riskdetector.utils.websocket.dto.response.TaskFinishResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class GlobalWebSocketHandler extends TextWebSocketHandler {
    // 存储当前已经产生的会话
    public static final Set<WebSocketSession> webSocketSessions = new HashSet<>();
    // 存储当前可用的服务器信息+服务器会话，可通过serverId查询d4c051c3-c130-4408-941a-9bc8da1e8e39
    public static final Map<String, ServerInfo> availableServers_Info = new ConcurrentHashMap<>();
    public static final Map<String, WebSocketSession> availableServers_Session = new ConcurrentHashMap<>();
    // 方便通过session查询serverId
    public static final Map<WebSocketSession, String> availableServers_Session_rev = new ConcurrentHashMap<>();
    // 存储当前收到的响应（任务完成）
    public static final Map<String, Map<String,Object>> taskResults = new ConcurrentHashMap<>();
    // json转换相关
    public static final ObjectMapper objectMapper = new ObjectMapper();

    private ServerStatusRepository serverStatusRepository;

    private static final Logger logger = LoggerFactory.getLogger(GlobalWebSocketHandler.class);

    @Autowired
    public GlobalWebSocketHandler(ServerStatusRepository serverStatusRepository) {
        this.serverStatusRepository = serverStatusRepository;
    }


    // 当WebSocket连接建立时调用
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        super.afterConnectionEstablished(session);
        session.setTextMessageSizeLimit(10 * 1024 * 1024); // 例如设置为10MB
        webSocketSessions.add(session);
    }
    // 当WebSocket连接关闭时调用
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        super.afterConnectionClosed(session, status);
        // 可以在这里做一些清理工作
        webSocketSessions.remove(session); // 移除已关闭的连接
        String serverId = availableServers_Session_rev.get(session);
        availableServers_Session.remove(session);
        availableServers_Info.remove(serverId);
        availableServers_Session_rev.remove(session);
    }

    // 当出现异常时调用
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        super.handleTransportError(session, exception);
    }

    // 当接收到客户端的消息时调用（通讯的核心）
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if (session == null || !session.isOpen()) {
            logger.error("收到消息但WebSocket会话无效或已关闭");
            return;
        }
        
        String payload = message.getPayload();
        if (payload == null || payload.isEmpty()) {
            logger.warn("收到空消息，忽略处理");
            sendMsg(session, MsgType.ERROR, "Empty message received");
            return;
        }
        
        try {
            // 将这个请求反序列化为一个java对象
            WebSocketMsg<?> webSocketMsg = objectMapper.readValue(payload, WebSocketMsg.class);
            if (webSocketMsg.getType() == null) {
                logger.warn("收到消息类型为空的请求");
                sendMsg(session, MsgType.ERROR, "Message type is null");
                return;
            }
            
            logger.debug("收到WebSocket消息，类型: {}", webSocketMsg.getType());
            
            switch (webSocketMsg.getType()) {
                case HANDSHAKE_REQUEST:
                    registerServer(payload, session);
                    break;
                case TASK_COMPLETED:
                    getResult(payload, session);
                    break;
                case HANDSHAKE_REMOVE:
                    removeServer(payload, session);
                    break;
                default:
                    // 未知命令
                    logger.warn("收到未知命令类型: {}", webSocketMsg.getType());
                    sendMsg(session, MsgType.ERROR, "Unknown command type: " + webSocketMsg.getType());
            }
        } catch (IOException e) {
            logger.error("解析WebSocket消息失败", e);
            sendMsg(session, MsgType.ERROR, "Failed to parse message: " + e.getMessage());
        } catch (Exception e) {
            logger.error("处理WebSocket消息时发生异常", e);
            sendMsg(session, MsgType.ERROR, "Internal error: " + e.getMessage());
        }
    }
    /**
     * 发送WebSocket消息
     * 
     * @param session WebSocket会话
     * @param msgType 消息类型
     * @param data 消息数据
     * @throws IOException 如果消息发送失败
     */
    public static void sendMsg(WebSocketSession session, MsgType msgType, Object data) throws IOException {
        if (session == null || !session.isOpen()) {
            throw new IOException("WebSocket会话无效或已关闭");
        }
        
        try {
            String messageJson = objectMapper.writeValueAsString(new WebSocketMsg<>(msgType, data));
            session.sendMessage(new TextMessage(messageJson.getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException e) {
            throw new IOException("消息序列化失败: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new IOException("消息发送失败: " + e.getMessage(), e);
        }
    }
    /**
     * 处理任务完成消息，获取任务结果
     * 
     * @param payload 消息内容
     * @param session WebSocket会话
     * @throws IOException 如果消息处理失败
     */
    public void getResult(String payload, WebSocketSession session) throws IOException {
        try {
            // 使用 TypeReference 指定具体的泛型类型
            WebSocketMsg<TaskFinishResponse> webSocketMsg = objectMapper.readValue(payload, new TypeReference<>() {});
            TaskFinishResponse result = webSocketMsg.getData();
            
            if (result == null) {
                logger.warn("收到任务完成消息但结果为空");
                sendMsg(session, MsgType.ERROR, "Task result is null");
                return;
            }
            
            if (result.getTaskId() == null || result.getTaskId().isEmpty()) {
                logger.warn("收到任务完成消息但任务ID为空");
                sendMsg(session, MsgType.ERROR, "Task ID is null or empty");
                return;
            }
            
            // 存储任务结果
            taskResults.put(result.getTaskId(), result.getData());
            logger.info("成功接收并存储任务结果，任务ID: {}", result.getTaskId());
            
            // 确认接收到结果
            sendMsg(session, MsgType.RESPONSE, "Task result received for task: " + result.getTaskId());
        } catch (IOException e) {
            logger.error("解析任务完成消息失败", e);
            throw new IOException("Failed to parse task completion message", e);
        }
    }
    /**
     * 注册服务器
     * 
     * @param payload 消息内容
     * @param session WebSocket会话
     * @throws IOException 如果消息处理失败
     */
    public void registerServer(String payload, WebSocketSession session) throws IOException {
        try {
            // 使用 TypeReference 指定具体的泛型类型
            WebSocketMsg<ServerInfo> webSocketMsg = objectMapper.readValue(payload, new TypeReference<>() {});
            ServerInfo serverInfo = webSocketMsg.getData();
            
            if (serverInfo == null) {
                logger.warn("收到服务器注册请求但服务器信息为空");
                sendMsg(session, MsgType.ERROR, "Server info is null");
                return;
            }
            
            String serverId = serverInfo.getServerId();
            if (serverId == null || serverId.isEmpty()) {
                logger.warn("收到服务器注册请求但服务器ID为空");
                sendMsg(session, MsgType.ERROR, "Server ID is null or empty");
                return;
            }
            
            // 检查服务器能力列表
            if (serverInfo.getCapabilities() == null || serverInfo.getCapabilities().isEmpty()) {
                logger.warn("服务器 {} 注册但没有提供能力列表", serverId);
                // 仍然允许注册，但发出警告
            }
            
            // 注册到映射中
            availableServers_Info.put(serverId, serverInfo);
            availableServers_Session.put(serverId, session);
            availableServers_Session_rev.put(session, serverId);
            
            // 保存到数据库前，检查相同serverId的记录
            try {
                List<ServerInfo> existingServer = serverStatusRepository.findByServerId(serverId);
                if (existingServer.size() == 1) {
                    // 如果只有一条记录，直接更新该记录
                    ServerInfo existing = existingServer.getFirst();
                    // 保存ID以保持记录的一致性
                    serverInfo.setId(existing.getId());
                } else {
                    // 如果有多条记录或没有记录，删除所有再保存
                    serverStatusRepository.deleteAll(existingServer);
                }
                serverStatusRepository.save(serverInfo);
            } catch (Exception e) {
                logger.error("保存服务器信息到数据库失败", e);
                // 继续处理，不影响注册流程
            }
            
            logger.info("服务器 {} 注册成功，提供了 {} 个能力", serverId, 
                    serverInfo.getCapabilities() != null ? serverInfo.getCapabilities().size() : 0);
            
            // 发送注册成功响应
            sendMsg(session, MsgType.RESPONSE, 
                    new RegisterResultResponse(true, "Registered and updated client info successfully", serverInfo));
        } catch (IOException e) {
            logger.error("解析服务器注册消息失败", e);
            throw new IOException("Failed to parse server registration message", e);
        }
    }

    /**
     * 移除服务器
     * 
     * @param payload 消息内容
     * @param session WebSocket会话
     * @throws IOException 如果消息处理失败
     */
    public void removeServer(String payload, WebSocketSession session) throws IOException {
        try {
            // 使用 TypeReference 指定具体的泛型类型
            WebSocketMsg<String> webSocketMsg = objectMapper.readValue(payload, new TypeReference<>() {});
            String serverId = webSocketMsg.getData();
            
            if (serverId == null || serverId.isEmpty()) {
                logger.warn("收到服务器移除请求但服务器ID为空");
                sendMsg(session, MsgType.ERROR, "Server ID is null or empty");
                return;
            }
            
            // 检查服务器是否存在
            if (!availableServers_Info.containsKey(serverId)) {
                logger.warn("尝试移除不存在的服务器: {}", serverId);
                sendMsg(session, MsgType.ERROR, "Server not found: " + serverId);
                return;
            }
            
            // 移除服务器
            availableServers_Info.remove(serverId);
            WebSocketSession serverSession = availableServers_Session.remove(serverId);
            if (serverSession != null) {
                availableServers_Session_rev.remove(serverSession);
            }
            
            logger.info("服务器 {} 已成功移除", serverId);
            
            // 发送移除成功响应
            sendMsg(session, MsgType.RESPONSE, 
                    new RegisterResultResponse(true, "Server removed successfully", null));
            
            // 尝试从数据库中移除服务器信息
            try {
                List<ServerInfo> existingServer = serverStatusRepository.findByServerId(serverId);
                if (!existingServer.isEmpty()) {
                    serverStatusRepository.deleteAll(existingServer);
                    logger.info("服务器 {} 的信息已从数据库中移除", serverId);
                }
            } catch (Exception e) {
                logger.error("从数据库中移除服务器信息失败", e);
                // 继续处理，不影响移除流程
            }
        } catch (IOException e) {
            logger.error("解析服务器移除消息失败", e);
            throw new IOException("Failed to parse server removal message", e);
        }
    }


}
