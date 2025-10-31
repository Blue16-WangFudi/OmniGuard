import 'package:intl/intl.dart';

class AlertInfo {
  final String type;
  final DateTime timestamp;
  final String operator;
  final String duration;
  final String area;
  
  AlertInfo({
    required this.type,
    required this.timestamp,
    required this.operator,
    required this.duration,
    required this.area,
  });

  factory AlertInfo.fromJson(Map<String, dynamic> json) {
    return AlertInfo(
      type: json['type'] ?? '',
      timestamp: json['timestamp'] != null 
        ? DateTime.parse(json['timestamp']) 
        : DateTime.now(),
      operator: json['operator'] ?? '',
      duration: json['duration'] ?? '',
      area: json['area'] ?? '',
    );
  }

  Map<String, dynamic> toJson() {
    return {
      'type': type,
      'timestamp': timestamp.toIso8601String(),
      'operator': operator,
      'duration': duration,
      'area': area,
    };
  }

  // 获取格式化的时间
  String getFormattedTime() {
    return DateFormat('yyyy年MM月dd日 HH:mm:ss').format(timestamp);
  }

  // 模拟生成告警数据
  static AlertInfo generateMockAlert() {
    final alertTypes = ['高危设备操作记录', '未授权人员闯入', '危险动作告警'];
    final operators = ['王涪迪', '郭锦锐', '陶莎',"潘文哲",'未知'];
    final areas = ['生产车间1', '生产车间2'];
    
    final now = DateTime.now();
    final alertType = alertTypes[now.second % alertTypes.length];
    final operator = operators[now.second % operators.length];
    final area = areas[now.second % areas.length];
    final duration = '${now.second % 10}分${now.second}秒';
    
    return AlertInfo(
      type: alertType,
      timestamp: now,
      operator: operator,
      duration: duration,
      area: area,
    );
  }
}