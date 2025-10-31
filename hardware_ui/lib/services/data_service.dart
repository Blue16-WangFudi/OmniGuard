import 'dart:async';
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/environment_data.dart';
import '../models/alert_info.dart';

class DataService {
  // 单例模式
  static final DataService _instance = DataService._internal();
  factory DataService() => _instance;
  DataService._internal();

  // API基础URL
  final String _baseUrl = 'https://api.omniguard.example.com';
  
  // 获取环境数据
  Future<EnvironmentData> fetchEnvironmentData(String areaId) async {
    try {
      // 实际项目中应该从API获取数据
      // final response = await http.get(Uri.parse('$_baseUrl/environment/$areaId'));
      // if (response.statusCode == 200) {
      //   return EnvironmentData.fromJson(json.decode(response.body));
      // }
      
      // 模拟数据
      return EnvironmentData.generateMockData();
    } catch (e) {
      print('获取环境数据失败: $e');
      return EnvironmentData(
        temperature: 25.0,
        humidity: 60.0,
        light: 500.0,
        smoke: 0.1,
      );
    }
  }

  // 获取告警信息列表
  Future<List<AlertInfo>> fetchAlertInfo(String areaId) async {
    try {
      // 实际项目中应该从API获取数据
      // final response = await http.get(Uri.parse('$_baseUrl/alerts/$areaId'));
      // if (response.statusCode == 200) {
      //   final List<dynamic> alertsJson = json.decode(response.body);
      //   return alertsJson.map((json) => AlertInfo.fromJson(json)).toList();
      // }
      
      // 模拟数据
      return [AlertInfo.generateMockAlert()];
    } catch (e) {
      print('获取告警信息失败: $e');
      return [];
    }
  }

  // 获取区域列表
  Future<List<String>> fetchAreas() async {
    try {
      // 实际项目中应该从API获取数据
      // final response = await http.get(Uri.parse('$_baseUrl/areas'));
      // if (response.statusCode == 200) {
      //   final List<dynamic> areasJson = json.decode(response.body);
      //   return areasJson.map((json) => json['name'].toString()).toList();
      // }
      
      // 模拟数据
      return ['生产车间1', '生产车间2'];
    } catch (e) {
      print('获取区域列表失败: $e');
      return ['生产车间1'];
    }
  }

  // 上报告警信息（例如手动触发告警）
  Future<bool> reportAlert(AlertInfo alert) async {
    try {
      // 实际项目中应该向API发送数据
      // final response = await http.post(
      //   Uri.parse('$_baseUrl/alerts'),
      //   headers: {'Content-Type': 'application/json'},
      //   body: json.encode(alert.toJson()),
      // );
      // return response.statusCode == 200 || response.statusCode == 201;
      
      // 模拟成功
      return true;
    } catch (e) {
      print('上报告警信息失败: $e');
      return false;
    }
  }
}