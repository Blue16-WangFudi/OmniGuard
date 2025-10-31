# OmniGuard 项目说明

OmniGuard 是一个由「核心服务端」「计算端」「桌面前端」「硬件展示端」构成的多端协同系统，用于风险检测、特征提取与可视化展示。项目采用分层与模块化设计，计算端主动连接核心服务端，通过 WebSocket 接收任务并回传结果，前端负责展示，硬件端用于在设备上位机进行演示与监控。

---

## 架构与模块

- `core_service`（服务器后端）：Java Spring Boot（3.3.x），提供 HTTP API、任务分发与 WebSocket 通道、对象存储（OSS/OBS）集成、数据库（JPA/MongoDB）等服务。
- `sub_service`（计算端）：Python 3.11+，负责音频/图像/视频/文本特征提取与检测，生成报告并通过 WebSocket 主动回连到 `core_service`。
- `desktop_ui`（桌面前端）：Flutter 应用，用于在桌面/Web 环境中展示检测结果与控制面板。
- `hardware_ui`（硬件展示端）：Flutter 应用，用于硬件上位机场景的演示与监控界面。

### 简化数据流

1. 启动 `core_service`，提供 Web/API 与 WebSocket 服务。
2. 启动 `sub_service`，加载 `config.yaml` 后主动连接 `core_service` 的 WebSocket。
3. `core_service` 分发任务；`sub_service` 执行能力模块，生成报告并回传状态/结果。
4. `desktop_ui` 与 `hardware_ui` 订阅/调用后端接口进行展示与交互。

---

## 环境准备

- Java 与构建
  - `JDK 21`（兼容 Spring Boot 3.3.x）
  - Maven Wrapper（已内置）：Windows 使用 `mvnw.cmd`
- Python 与依赖
  - `Python 3.11+`
  - 建议使用 `venv` 或 `conda` 管理环境
- Flutter 与前端
  - Flutter SDK 3.x（建议）
  - 开发设备配置（Windows/Web/Android/iOS 视目标平台而定）

---

## 快速开始

### 1) 启动核心服务端 `core_service`

- 进入目录：`e:\dev_workspace\omniguard\core_service`
- 构建与运行（Windows）：
  - 构建：`mvnw.cmd clean package`
  - 运行开发模式：`mvnw.cmd spring-boot:run`
  - 生产运行（打包 Jar 后）：`java -jar target\riskdetector-*.jar`
- 默认端口与配置请查看 `src/main/resources`（若有 `application.yml`/`application.properties`），确认 WebSocket 端点与 API 路由。

### 2) 启动计算端 `sub_service`

- 进入目录：`e:\dev_workspace\omniguard\sub_service`
- 创建并激活虚拟环境（示例，PowerShell）：
  - `python -m venv .venv`
  - `./.venv/Scripts/Activate.ps1`
- 安装依赖：`pip install -r requirements.txt`
- 配置文件：先拷贝 `config.example.yaml` 为 `config.yaml`，并按下述说明填写参数。
- 运行：`python main.py`
- 运行日志将打印连接与任务执行状态，报告文件默认生成在 `temp/` 目录（如 `detection_report.md`、`detection_report.html`）。

### 3) 启动桌面前端 `desktop_ui`

- 进入目录：`e:\dev_workspace\omniguard\desktop_ui`
- 安装依赖：`flutter pub get`
- 调试运行：
  - Windows 桌面：`flutter run -d windows`
  - Web：`flutter run -d chrome`
- 构建：
  - Windows：`flutter build windows`
  - Web：`flutter build web`

### 4) 启动硬件展示端 `hardware_ui`

- 进入目录：`e:\dev_workspace\omniguard\hardware_ui`
- 安装依赖：`flutter pub get`
- 调试运行（举例）：
  - Windows 桌面：`flutter run -d windows`
  - Android/iOS：按目标设备配置 SDK 与驱动后使用 `flutter run -d <device>`
- 构建：根据目标平台执行 `flutter build <platform>`

---

## 计算端配置说明（`sub_service/config.yaml`）

`sub_service/config.py` 会从 `config.yaml` 读取以下关键项（示例结构）：

```yaml
server:
  id: "worker-001" # 计算端唯一标识
  name: "EdgeNode-01" # 计算端名称
  url: "ws://localhost:8080/ws" # 后端 WebSocket 地址（示例）
  network_adapter: "Ethernet0" # 上报系统信息时使用的网卡名称
  report_interval: 5 # 上报间隔（秒）
  retry: 3 # WebSocket 断线重连间隔（秒）
  capabilities: # 计算端能力列表（对应 modules）
    - name: "image_feature"
      module:
        name: "model_image_feature"
        entry: "run"
    - name: "video_feature"
      module:
        name: "model_video_feature"
        entry: "run"
  oss: # 阿里云 OSS（可选）
    region: "cn-hangzhou"
    api_key: "<AK>"
    api_secret: "<SK>"
    endpoint: "https://oss-cn-hangzhou.aliyuncs.com"
    bucket_name: "<bucket>"
  obs: # 华为云 OBS（可选）
    bucket: "<bucket>"
    ak: "<AK>"
    sk: "<SK>"
    server: "https://obsgw.cn-north-4.myhuaweicloud.com"
    endpoint: "https://obs.cn-north-4.myhuaweicloud.com"

Qwen:
  api_key: "<QWEN_API_KEY>"
  base_url: "https://dashscope.aliyuncs.com/"

ChatGLM:
  api_key: "<GLM_API_KEY>"
  base_url: "https://open.bigmodel.cn/"

Ollama:
  api_key: "<OLLAMA_API_KEY>"
  base_url: "http://localhost:11434/"
```

- `server.url`：必须为后端的 WebSocket 地址，示例为 `ws://<host>:<port>/<path>`。
- `capabilities`：声明本机可执行的检测能力，`module.name` 对应 `sub_service/modules/` 下的 Python 模块名，`entry` 为该模块的入口函数。
- OSS/OBS：若使用对象存储，请正确配置 AK/SK、`endpoint` 与 `bucket`；后端 `core_service` 也需配置相应的对象存储支持。

---

## 目录结构

```
e:\dev_workspace\omniguard
├── core_service/         # Spring Boot 后端（Web/API、WebSocket、存储与数据库）
├── sub_service/          # Python 计算端（能力模块、WebSocket 客户端、报告生成）
├── desktop_ui/           # Flutter 桌面/Web 前端
└── hardware_ui/          # Flutter 硬件展示端
```

---

## 运行与调试建议

- 后端（core_service）
  - 启动前确认数据库与对象存储配置；如使用 WebSocket，确认端点路由与端口未占用。
  - 单元测试：`mvnw.cmd test`
- 计算端（sub_service）
  - 启动前确认 `config.yaml` 的 `server.url` 指向后端 WebSocket。
  - 观察日志：连接成功后会周期性上报状态（受 `report_interval` 控制）。
- 前端（desktop_ui / hardware_ui）
  - 根据目标平台选择设备与通道（Windows/Web/Android/iOS）。
  - 若需对接后端 API，确保后端地址与跨域/网络策略可用。

---

## 开发规范（约定）

- 代码原则：遵循 SOLID、KISS 与 DRY，函数/方法建议控制在 50 行以内。
- 错误处理：I/O、网络、数据库操作等需显式异常处理（如 try-catch / try-except）。
- 注释规范：函数头注释包含功能描述、输入输出、异常与边界说明；重要逻辑块需注释意图（中文）。
- 分层结构：后端遵循 Controller / Service / Repository 分层，禁止 Controller 直接操作数据库。
- 配置管理：通过 `config.yaml`、`application.yml`、`.env` 等统一管理，不硬编码敏感信息。
- 测试：各模块应具备必要的单元测试或标注测试点。

---

## 常见问题（FAQ）

- WebSocket 连接失败
  - 检查 `server.url` 是否为有效的 ws 地址；确认后端已启动且端口未被占用。
- 对象存储报错
  - 确认 AK/SK、`endpoint`、`bucket` 正确；本地网络可访问云端。
- 依赖安装失败（Python/Flutter/Java）
  - Python：使用干净虚拟环境安装；清理重复/冲突依赖。
  - Flutter：执行 `flutter doctor` 并根据提示修复 SDK 与设备问题。
  - Java：确认使用 JDK 21 并清理本地 Maven 缓存后重试。

---

## 许可证与致谢

- 许可证信息未在仓库中声明，如需开源或分发，请先补充许可证文件。
- 依赖项详见各模块的 `pom.xml`、`requirements.txt`、`pubspec.yaml`。

---

## 贡献与交流

- 欢迎通过 Issue/PR 反馈问题与贡献代码。
- 开发建议：在各模块内新增/修改功能时，更新本 README 或为该模块补充单独的说明文档。
