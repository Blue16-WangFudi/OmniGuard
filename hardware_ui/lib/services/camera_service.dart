import 'package:camera/camera.dart';
import 'package:permission_handler/permission_handler.dart';

class CameraService {
  // 单例模式
  static final CameraService _instance = CameraService._internal();
  factory CameraService() => _instance;
  CameraService._internal();

  List<CameraDescription> _cameras = [];
  CameraController? _controller;

  // 初始化摄像头
  Future<void> initCameras() async {
    // 请求相机权限
    final status = await Permission.camera.request();
    if (status.isGranted) {
      _cameras = await availableCameras();
    }
  }

  // 获取可用摄像头列表
  List<CameraDescription> get cameras => _cameras;

  // 创建摄像头控制器
  Future<CameraController> initCameraController(CameraDescription camera) async {
    // 如果已有控制器，先释放
    if (_controller != null) {
      await _controller!.dispose();
    }

    // 创建新控制器
    _controller = CameraController(
      camera,
      ResolutionPreset.high,
      enableAudio: false,
    );

    // 初始化控制器
    await _controller!.initialize();
    return _controller!;
  }

  // 释放资源
  Future<void> dispose() async {
    if (_controller != null) {
      await _controller!.dispose();
      _controller = null;
    }
  }

  // 获取摄像头名称
  String getCameraName(CameraDescription camera) {
    if (camera.name.contains('back')) {
      return '后置摄像头';
    } else if (camera.name.contains('front')) {
      return '前置摄像头';
    } else {
      return '摄像头 ${camera.name}';
    }
  }
}