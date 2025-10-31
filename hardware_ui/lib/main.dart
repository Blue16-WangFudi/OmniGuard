import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'package:flutter/services.dart';
import 'package:permission_handler/permission_handler.dart';

import 'screens/monitoring_screen.dart';

void main() async {
  // 设置沉浸式系统UI模式
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.immersiveSticky);
  // 设置状态栏透明样式
  SystemChrome.setSystemUIOverlayStyle(const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      systemNavigationBarColor: Colors.transparent,
  ));
  WidgetsFlutterBinding.ensureInitialized();
  
  // 请求相机权限
  await Permission.camera.request();
  
  // 获取可用的摄像头列表
  final cameras = await availableCameras();
  runApp(MainApp(cameras: cameras));
}

class MainApp extends StatelessWidget {
  final List<CameraDescription> cameras;
  
  const MainApp({super.key, required this.cameras});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'OmniGuard AI',
      theme: ThemeData(
        primaryColor: const Color(0xFFFFAA00),
        scaffoldBackgroundColor: Colors.black,
        appBarTheme: const AppBarTheme(
          backgroundColor: Colors.black,
          foregroundColor: Colors.white,
        ),
      ),
      home: MonitoringScreen(cameras: cameras),
      debugShowCheckedModeBanner: false,
    );
  }
}
