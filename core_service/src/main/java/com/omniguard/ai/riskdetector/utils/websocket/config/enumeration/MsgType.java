package com.omniguard.ai.riskdetector.utils.websocket.config.enumeration;

/**
 * WebSocket消息类型枚举
 * 用于标识不同类型的WebSocket消息
 */
public enum MsgType {
    /** 握手请求 - 服务器注册 */
    HANDSHAKE_REQUEST,
    /** 握手移除 - 服务器注销 */
    HANDSHAKE_REMOVE,
    /** 任务分配 - 向计算服务器分配任务 */
    TASK_ASSIGNMENT,
    /** 任务完成 - 计算服务器返回任务结果 */
    TASK_COMPLETED,
    /** 当前状态 - 获取服务器当前状态 */
    CURRENT_STATUS,
    /** 响应消息 - 通用响应 */
    RESPONSE,
    /** 错误消息 - 处理过程中的错误 */
    ERROR,
    /** 其他消息类型 */
    OTHER
}
