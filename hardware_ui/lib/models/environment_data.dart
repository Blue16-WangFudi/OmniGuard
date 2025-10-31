class EnvironmentData {
  final double temperature;
  final double humidity;
  final double light;
  final double smoke;

  EnvironmentData({
    required this.temperature,
    required this.humidity,
    required this.light,
    required this.smoke,
  });

  factory EnvironmentData.fromJson(Map<String, dynamic> json) {
    return EnvironmentData(
      temperature: json['temperature']?.toDouble() ?? 0.0,
      humidity: json['humidity']?.toDouble() ?? 0.0,
      light: json['light']?.toDouble() ?? 0.0,
      smoke: json['smoke']?.toDouble() ?? 0.0,
    );
  }

  Map<String, double> toMap() {
    return {
      '温度': temperature,
      '湿度': humidity,
      '光照': light,
      '烟雾浓度': smoke,
    };
  }

  // 模拟数据生成
  static EnvironmentData generateMockData() {
    final now = DateTime.now();
    return EnvironmentData(
      temperature: 25.5 + (now.second % 5),
      humidity: 65.0 + (now.second % 10),
      light: 800.0 + (now.second * 10),
      smoke: 0.2 + (now.second % 10) / 100,
    );
  }
}