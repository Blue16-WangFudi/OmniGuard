import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'package:intl/intl.dart';
import 'dart:async';

import '../cam_test.dart';
import '../models/environment_data.dart';
import '../models/alert_info.dart';
import '../services/camera_service.dart';
import '../services/data_service.dart';

class MonitoringScreen extends StatefulWidget {
  final List<CameraDescription> cameras;
  
  const MonitoringScreen({super.key, required this.cameras});

  @override
  State<MonitoringScreen> createState() => _MonitoringScreenState();
}

class _MonitoringScreenState extends State<MonitoringScreen> {
  late CameraController _controller;
  late Future<void> _initializeControllerFuture;
  CameraDescription? _selectedCamera;
  Timer? _timer;
  String _currentDateTime = '';
  String _selectedArea = '生产车间1';
  
  // 服务
  final CameraService _cameraService = CameraService();
  final DataService _dataService = DataService();
  
  // 环境数据
  Map<String, double> _environmentData = {
    '温度': 25.5,
    '湿度': 65.0,
    '光照': 800.0,
    '烟雾浓度': 0.2,
  };
  
  // 告警信息列表
  List<AlertInfo> _alertList = [];
  
  @override
  void initState() {
    super.initState();
    
    // 确保_initializeControllerFuture总是被初始化，即使没有相机
    _initializeControllerFuture = Future.value();
    
    // 初始化选择第一个摄像头
    if (widget.cameras.isNotEmpty) {
      _selectedCamera = widget.cameras.first;
      _initCamera(_selectedCamera!);
    }
    
    // 更新当前时间
    _updateDateTime();
    _timer = Timer.periodic(const Duration(seconds: 1), (timer) {
      _updateDateTime();
    });
    
    // 获取环境数据
    _fetchEnvironmentData();
    
    // 获取告警信息
    _fetchAlertInfo();
  }
  
  void _updateDateTime() {
    final now = DateTime.now();
    final formatter = DateFormat('yyyy年MM月dd日 HH:mm:ss');
    setState(() {
      _currentDateTime = formatter.format(now);
    });
  }
  
  Future<void> _initCamera(CameraDescription camera) async {
    try {
      _controller = await _cameraService.initCameraController(camera);
      _initializeControllerFuture = _controller.initialize();
      setState(() {});
    } catch (e) {
      print('相机初始化错误: $e');
      // 确保即使初始化失败，_initializeControllerFuture也有一个值
      _initializeControllerFuture = Future.value();
    }
  }
  
  // 获取环境数据
  Future<void> _fetchEnvironmentData() async {
    Future.delayed(const Duration(seconds: 5), () async {
      final data = await _dataService.fetchEnvironmentData(_selectedArea);
      setState(() {
        _environmentData = data.toMap();
      });
      _fetchEnvironmentData(); // 循环获取数据
    });
  }
  
  // 获取告警信息
  Future<void> _fetchAlertInfo() async {
    Future.delayed(const Duration(seconds: 1), () async {
      if (_alertList.length < 10) {
        final alerts = await _dataService.fetchAlertInfo(_selectedArea);
        if (alerts.isNotEmpty) {
          setState(() {
            _alertList.add(alerts.first);
          });
        }
      }
      _fetchAlertInfo(); // 循环获取数据
    });
  }
  
  @override
  void dispose() {
    _controller.dispose();
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Column(
        children: [
          // 顶部导航栏
          _buildAppBar(),
          
          // 主体内容
          Expanded(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // 左侧摄像头区域
                Expanded(
                  flex: 3,
                  child: _buildCameraView(),
                ),
                
                // 右侧信息区域
                Expanded(
                  flex: 1,
                  child: _buildInfoPanel(),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
  
  Widget _buildAppBar() {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
      color: Colors.black,
      child: Row(
        children: [
          // 左侧Logo和标题
          Row(
            children: [
              Image.asset("assets/images/logo.png",
              width: 64,
              height: 64),
              const SizedBox(width: 8),
              const Text(
                '全智卫安',
                style: TextStyle(color: Colors.white, fontSize: 32, fontWeight: FontWeight.bold),
              ),
              const SizedBox(width: 20),
              Text(
                'OmniGuard AI',
                style: TextStyle(color: Theme.of(context).primaryColor, fontSize: 16),
              ),
            ],
          ),
          
          const Spacer(),
          
          // 右侧功能按钮
          Row(
            children: [
              // 邮件图标
              IconButton(
                icon: const Icon(Icons.email_outlined, color: Colors.white),
                onPressed: () {},
              ),
              
              // 设置图标
              IconButton(
                icon: const Icon(Icons.settings, color: Colors.white),
                onPressed: () {
                Navigator.push(
                  context,
                  MaterialPageRoute(builder: (context) => CameraApp()),
                );
              },
              ),
              
              // 用户头像
              CircleAvatar(
                backgroundColor: Theme.of(context).primaryColor,
                radius: 16,
                child: const Text('管理', style: TextStyle(fontSize: 12)),
              ),
            ],
          ),
        ],
      ),
    );
  }
  
  Widget _buildCameraView() {
    return Container(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // 实时监控标题和时间
          Row(
            children: [
              const Text(
                '实时监控',
                style: TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.bold),
              ),
              const Spacer(),
              Text(
                _currentDateTime,
                style: const TextStyle(color: Colors.white70),
              ),
              const SizedBox(width: 16),
              // 区域选择下拉框
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
                decoration: BoxDecoration(
                  color: Colors.grey[850],
                  borderRadius: BorderRadius.circular(4),
                ),
                child: DropdownButton<String>(
                  value: _selectedArea,
                  dropdownColor: Colors.grey[850],
                  style: const TextStyle(color: Colors.white),
                  underline: Container(),
                  icon: const Icon(Icons.arrow_drop_down, color: Colors.white),
                  items: const [
                    DropdownMenuItem(value: '生产车间1', child: Text('生产车间1')),
                    DropdownMenuItem(value: '生产车间2', child: Text('生产车间2')),
                  ],
                  onChanged: (value) {
                    setState(() {
                      _selectedArea = value!;
                    });
                  },
                ),
              ),
            ],
          ),
          
          const SizedBox(height: 16),
          
          // 摄像头视图
          Expanded(
            child: Container(
              decoration: BoxDecoration(
                color: Colors.black,
                border: Border.all(color: Colors.grey[800]!),
                borderRadius: BorderRadius.circular(8),
              ),
              child: ClipRRect(
                borderRadius: BorderRadius.circular(8),
                child: Stack(
                  children: [
                    // 摄像头预览
                    FutureBuilder<void>(
                      future: _initializeControllerFuture,
                      builder: (context, snapshot) {
                        if (snapshot.connectionState == ConnectionState.done) {
                           return Transform.rotate(
                            angle: 180 * 3.14159 / 180, // 顺时针旋转90度
                            child: CameraPreview(_controller),
                          );
                        } else {
                          return const Center(child: CircularProgressIndicator());
                        }
                      },
                    ),
                    
                    // 底部控制按钮
                    Positioned(
                      bottom: 16,
                      left: 16,
                      child: Row(
                        children: [
                          // 录制按钮
                          CircleAvatar(
                            backgroundColor: Colors.black54,
                            child: IconButton(
                              icon: const Icon(Icons.videocam, color: Colors.white),
                              onPressed: () {},
                            ),
                          ),
                          
                          const SizedBox(width: 16),
                          
                          // 拍照按钮
                          CircleAvatar(
                            backgroundColor: Colors.black54,
                            child: IconButton(
                              icon: const Icon(Icons.camera_alt, color: Colors.white),
                              onPressed: () {},
                            ),
                          ),
                        ],
                      ),
                    ),
                    
                    // 摄像头选择按钮
                    Positioned(
                      top: 16,
                      right: 16,
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
                        decoration: BoxDecoration(
                          color: Colors.black54,
                          borderRadius: BorderRadius.circular(4),
                        ),
                        child: DropdownButton<CameraDescription>(
                          value: _selectedCamera,
                          dropdownColor: Colors.black87,
                          style: const TextStyle(color: Colors.white),
                          underline: Container(),
                          icon: const Icon(Icons.arrow_drop_down, color: Colors.white),
                          items: widget.cameras.map((camera) {
                            return DropdownMenuItem<CameraDescription>(
                              value: camera,
                              child: Text(
                                _cameraService.getCameraName(camera),
                                style: const TextStyle(fontSize: 12),
                              ),
                            );
                          }).toList(),
                          onChanged: (CameraDescription? camera) {
                            if (camera != null && camera != _selectedCamera) {
                              setState(() {
                                _selectedCamera = camera;
                              });
                              _controller.dispose();
                              _initCamera(camera);
                            }
                          },
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
          
          const SizedBox(height: 16),
          
          // 环境数据展示
          Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: Colors.grey[900],
              borderRadius: BorderRadius.circular(8),
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceAround,
              children: _environmentData.entries.map((entry) {
                IconData icon;
                Color color;
                
                switch(entry.key) {
                  case '温度':
                    icon = Icons.thermostat;
                    color = Colors.red;
                    break;
                  case '湿度':
                    icon = Icons.water_drop;
                    color = Colors.blue;
                    break;
                  case '光照':
                    icon = Icons.wb_sunny;
                    color = Colors.amber;
                    break;
                  case '烟雾浓度':
                    icon = Icons.cloud;
                    color = Colors.grey;
                    break;
                  default:
                    icon = Icons.sensors;
                    color = Colors.green;
                }
                
                return Column(
                  children: [
                    Icon(icon, color: color),
                    const SizedBox(height: 4),
                    Text(
                      entry.key,
                      style: const TextStyle(color: Colors.white70, fontSize: 12),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      entry.value.toString(),
                      style: TextStyle(color: color, fontWeight: FontWeight.bold),
                    ),
                  ],
                );
              }).toList(),
            ),
          ),
        ],
      ),
    );
  }
  
  Widget _buildInfoPanel() {
    return Container(
      padding: const EdgeInsets.all(16),
      color: Colors.grey[900],
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text(
            '告警信息',
            style: TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.bold),
          ),
          
          const SizedBox(height: 16),
          
          // 告警信息列表
          Expanded(
            child: ListView.builder(
              itemCount: _alertList.length,
              itemBuilder: (context, index) {
                final alert = _alertList[index];
                Color alertColor;
                IconData alertIcon;
                
                switch(alert.type) {
                  case '高危设备操作记录':
                    alertColor = Colors.orange;
                    alertIcon = Icons.warning_amber;
                    break;
                  case '未授权人员闯入':
                    alertColor = Colors.red;
                    alertIcon = Icons.no_accounts;
                    break;
                  case '危险动作告警':
                    alertColor = Colors.blue;
                    alertIcon = Icons.dangerous;
                    break;
                  default:
                    alertColor = Colors.yellow;
                    alertIcon = Icons.error;
                }
                
                return Container(
                  margin: const EdgeInsets.only(bottom: 16),
                  padding: const EdgeInsets.all(16),
                  decoration: BoxDecoration(
                    color: Colors.grey[850],
                    borderRadius: BorderRadius.circular(8),
                    border: Border.all(color: alertColor.withOpacity(0.5)),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Icon(alertIcon, color: alertColor),
                          const SizedBox(width: 8),
                          Text(
                            alert.type,
                            style: TextStyle(color: alertColor, fontWeight: FontWeight.bold),
                          ),
                        ],
                      ),
                      const SizedBox(height: 8),
                      Text(
                        '${alert.getFormattedTime()} ${alert.area}',
                        style: const TextStyle(color: Colors.white70, fontSize: 12),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        '操作人：${alert.operator}',
                        style: const TextStyle(color: Colors.white),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        '操作时长：${alert.duration}',
                        style: const TextStyle(color: Colors.white),
                      ),
                    ],
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}