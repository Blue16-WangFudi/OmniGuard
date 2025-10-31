from config import obs_bucket_name
from obs_operation import  *

from datetime import datetime
import json


def generate_detection_report(json_data):
    """生成美观的静态HTML报告"""
    detection_type_mapping = {
        'RISK': '风险检测',
        'AI': 'AI生成检测'
    }
    
    # 计算统计数据
    stats = {
        "总检测记录": len(json_data['results']),
        "高风险记录": sum(1 for r in json_data['results'] if r.get('summary', {}).get('confidence', 0) > 0.7)
    }
    
    # 生成HTML报告
    html = f'''
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>OmniGuard 风险检测报告</title>
    <style>
        :root {{
            --primary-color: #4a6cf7;
            --secondary-color: #f7931e;
            --danger-color: #e74c3c;
            --success-color: #2ecc71;
            --warning-color: #f39c12;
            --info-color: #3498db;
            --light-color: #f8f9fa;
            --dark-color: #343a40;
            --border-color: #e9ecef;
            --text-color: #495057;
            --bg-color: #ffffff;
        }}
        
        * {{
            margin: 0;
            padding: 0;
            box-sizing: border-box;
        }}
        
        body {{
            font-family: "Helvetica Neue", Arial, "PingFang SC", "Hiragino Sans GB", "Microsoft YaHei", sans-serif;
            line-height: 1.6;
            color: var(--text-color);
            background-color: #f5f7fa;
            padding: 0;
            margin: 0;
        }}
        
        .container {{
            max-width: 1200px;
            margin: 0 auto;
            padding: 20px;
        }}
        
        header {{
            background: linear-gradient(135deg, var(--primary-color), #6a11cb);
            color: white;
            padding: 30px 0;
            text-align: center;
            border-radius: 10px;
            margin-bottom: 30px;
            box-shadow: 0 4px 6px rgba(0, 0, 0, 0.1);
        }}
        
        header h1 {{
            font-size: 2.5rem;
            margin-bottom: 10px;
        }}
        
        header p {{
            font-size: 1.1rem;
            opacity: 0.9;
        }}
        
        .stats-container {{
            display: flex;
            justify-content: space-between;
            margin-bottom: 30px;
            flex-wrap: wrap;
            gap: 20px;
        }}
        
        .stat-card {{
            flex: 1;
            min-width: 200px;
            background-color: var(--bg-color);
            border-radius: 10px;
            padding: 20px;
            text-align: center;
            box-shadow: 0 2px 4px rgba(0, 0, 0, 0.05);
            transition: transform 0.3s ease;
        }}
        
        .stat-card:hover {{
            transform: translateY(-5px);
        }}
        
        .stat-card h3 {{
            font-size: 1.8rem;
            color: var(--primary-color);
            margin-bottom: 10px;
        }}
        
        .stat-card p {{
            font-size: 1rem;
            color: var(--text-color);
        }}
        
        .results-container {{
            margin-bottom: 30px;
        }}
        
        .results-header {{
            display: flex;
            justify-content: space-between;
            align-items: center;
            margin-bottom: 20px;
        }}
        
        .results-header h2 {{
            font-size: 1.8rem;
            color: var(--dark-color);
        }}
        
        .filter-container {{
            display: flex;
            gap: 10px;
        }}
        
        .filter-btn {{
            padding: 8px 15px;
            background-color: var(--light-color);
            border: 1px solid var(--border-color);
            border-radius: 5px;
            cursor: pointer;
            transition: all 0.2s ease;
        }}
        
        .filter-btn:hover, .filter-btn.active {{
            background-color: var(--primary-color);
            color: white;
        }}
        
        .result-card {{
            background-color: var(--bg-color);
            border-radius: 10px;
            margin-bottom: 20px;
            overflow: hidden;
            box-shadow: 0 2px 4px rgba(0, 0, 0, 0.05);
            transition: box-shadow 0.3s ease;
        }}
        
        .result-card:hover {{
            box-shadow: 0 5px 15px rgba(0, 0, 0, 0.1);
        }}
        
        .result-header {{
            padding: 15px 20px;
            background-color: var(--light-color);
            border-bottom: 1px solid var(--border-color);
            cursor: pointer;
            display: flex;
            justify-content: space-between;
            align-items: center;
        }}
        
        .result-header h3 {{
            font-size: 1.2rem;
            color: var(--dark-color);
            display: flex;
            align-items: center;
            gap: 10px;
        }}
        
        .result-header .badge {{
            padding: 5px 10px;
            border-radius: 20px;
            font-size: 0.8rem;
            font-weight: bold;
            color: white;
        }}
        
        .badge-high {{
            background-color: var(--danger-color);
        }}
        
        .badge-medium {{
            background-color: var(--warning-color);
        }}
        
        .badge-low {{
            background-color: var(--success-color);
        }}
        
        .result-content {{
            padding: 0;
            max-height: 0;
            overflow: hidden;
            transition: max-height 0.5s ease, padding 0.3s ease;
        }}
        
        .result-content.active {{
            padding: 20px;
            max-height: 2000px;
        }}
        
        .info-section {{
            margin-bottom: 20px;
        }}
        
        .info-section h4 {{
            font-size: 1.1rem;
            color: var(--dark-color);
            margin-bottom: 10px;
            display: flex;
            align-items: center;
            gap: 8px;
        }}
        
        .info-section h4 i {{
            color: var(--primary-color);
        }}
        
        .info-grid {{
            display: grid;
            grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
            gap: 15px;
            margin-bottom: 15px;
        }}
        
        .info-item {{
            background-color: var(--light-color);
            padding: 10px 15px;
            border-radius: 5px;
            display: flex;
            flex-direction: column;
        }}
        
        .info-item span:first-child {{
            font-size: 0.9rem;
            color: var(--text-color);
            opacity: 0.8;
        }}
        
        .info-item span:last-child {{
            font-weight: bold;
            color: var(--dark-color);
        }}
        
        .data-files {{
            display: flex;
            flex-wrap: wrap;
            gap: 10px;
            margin-top: 10px;
        }}
        
        .data-file {{
            background-color: var(--light-color);
            padding: 10px 15px;
            border-radius: 5px;
            display: flex;
            align-items: center;
            gap: 8px;
        }}
        
        .data-file i {{
            color: var(--info-color);
        }}
        
        .analysis-section {{
            background-color: var(--light-color);
            padding: 15px;
            border-radius: 8px;
            margin-bottom: 20px;
        }}
        
        .analysis-overall {{
            font-size: 1.05rem;
            color: var(--dark-color);
            margin-bottom: 15px;
            padding: 10px;
            background-color: rgba(74, 108, 247, 0.05);
            border-left: 4px solid var(--primary-color);
            border-radius: 4px;
        }}
        
        .feature-points {{
            margin-top: 15px;
        }}
        
        .feature-point {{
            margin-bottom: 12px;
            padding-bottom: 12px;
            border-bottom: 1px dashed var(--border-color);
        }}
        
        .feature-point:last-child {{
            border-bottom: none;
            margin-bottom: 0;
            padding-bottom: 0;
        }}
        
        .feature-keyword {{
            font-weight: bold;
            color: var(--primary-color);
            margin-bottom: 5px;
            display: block;
        }}
        
        .suggestions-section {{
            background-color: rgba(46, 204, 113, 0.05);
            padding: 15px;
            border-radius: 8px;
            border-left: 4px solid var(--success-color);
        }}
        
        .suggestion-item {{
            margin-bottom: 10px;
            display: flex;
            align-items: flex-start;
            gap: 10px;
        }}
        
        .suggestion-item i {{
            color: var(--success-color);
            margin-top: 3px;
        }}
        
        footer {{
            text-align: center;
            padding: 20px 0;
            margin-top: 30px;
            color: var(--text-color);
            font-size: 0.9rem;
            border-top: 1px solid var(--border-color);
        }}
        
        .category-chart {{
            height: 200px;
            margin: 20px 0;
        }}
        
        @media (max-width: 768px) {{
            .container {{
                padding: 15px;
            }}
            
            header {{
                padding: 20px 0;
            }}
            
            header h1 {{
                font-size: 2rem;
            }}
            
            .stat-card {{
                min-width: 100%;
            }}
            
            .info-grid {{
                grid-template-columns: 1fr;
            }}
        }}
        
        /* 图标字体 */
        .icon {{
            display: inline-block;
            width: 1em;
            height: 1em;
            stroke-width: 0;
            stroke: currentColor;
            fill: currentColor;
            vertical-align: -0.125em;
        }}
        
        .chevron {{
            transition: transform 0.3s ease;
        }}
        
        .result-header.active .chevron {{
            transform: rotate(180deg);
        }}
    </style>
</head>
<body>
    <div class="container">
        <header>
            <h1>🛡️ OmniGuard 风险检测报告</h1>
            <p>生成时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}</p>
        </header>
        
        <div class="stats-container">
            <div class="stat-card">
                <h3>{stats['总检测记录']}</h3>
                <p>总检测记录</p>
            </div>
            <div class="stat-card">
                <h3>{stats['高风险记录']}</h3>
                <p>高风险记录</p>
            </div>
        </div>
        
        <div class="results-container">
            <div class="results-header">
                <h2>检测结果详情</h2>
                <div class="filter-container">
                    <button class="filter-btn active" data-filter="all">全部</button>
                    <button class="filter-btn" data-filter="high">高风险</button>
                    <button class="filter-btn" data-filter="medium">中风险</button>
                    <button class="filter-btn" data-filter="low">低风险</button>
                </div>
            </div>
'''
    
    # 生成每个检测结果的卡片
    for idx, result in enumerate(json_data['results'], 1):
        # 获取风险等级
        confidence = result.get('summary', {}).get('confidence', 0)
        risk_level = "high" if confidence > 0.7 else "medium" if confidence > 0.4 else "low"
        risk_level_text = "高风险" if confidence > 0.7 else "中风险" if confidence > 0.4 else "低风险"
        
        # 获取创建时间
        create_time = result.get('createTime', {})
        if isinstance(create_time, dict) and '$date' in create_time:
            # 处理MongoDB日期格式
            date_str = create_time['$date']
            if 'Z' in date_str:
                # ISO格式日期字符串
                try:
                    from dateutil import parser
                    create_time_formatted = parser.parse(date_str).strftime('%Y-%m-%d %H:%M:%S')
                except:
                    create_time_formatted = date_str
            else:
                # 时间戳
                try:
                    create_time_formatted = datetime.fromtimestamp(int(date_str) / 1000).strftime('%Y-%m-%d %H:%M:%S')
                except:
                    create_time_formatted = date_str
        else:
            # 假设是时间戳
            try:
                create_time_formatted = datetime.fromtimestamp(int(create_time) / 1000).strftime('%Y-%m-%d %H:%M:%S')
            except:
                create_time_formatted = str(create_time)
        
        # 获取检测类型和模式
        detection_type = detection_type_mapping.get(result.get('detectionType', ''), '未知')
        detection_mode = result.get('detectionMode', '未知')
        
        # 获取数据来源
        data_source = result.get('dataSource', {})
        province = data_source.get('province', '未知')
        city = data_source.get('city', '未知')
        phone_num = data_source.get('phoneNum', '未知')
        
        # 获取检测数据
        data_files = result.get('data', [])
        
        # 获取分析结果
        summary = result.get('summary', {})
        category = summary.get('category', '未知')
        confidence_percent = int(confidence * 100)
        analysis = summary.get('analysis', {})
        overall_analysis = analysis.get('overall', '无分析结果')
        feature_points = analysis.get('featurePoints', [])
        suggestions = summary.get('suggestions', [])
        
        # 获取ID
        result_id = result.get('_id', f'ID-{idx}')
        
        # 生成结果卡片HTML
        html += f'''
            <div class="result-card" data-risk="{risk_level}">
                <div class="result-header" onclick="toggleResult(this)">
                    <h3>
                        📌 检测记录 #{idx}
                        <span class="badge badge-{risk_level}">{risk_level_text}</span>
                    </h3>
                    <svg class="icon chevron" viewBox="0 0 1024 1024" width="16" height="16">
                        <path d="M512 714.667l-256-256 59.733-59.733L512 595.2l196.267-196.267L768 458.667z"/>
                    </svg>
                </div>
                <div class="result-content">
                    <div class="info-section">
                        <h4>🔍 基本信息</h4>
                        <div class="info-grid">
                            <div class="info-item">
                                <span>检测ID</span>
                                <span>{result_id}</span>
                            </div>
                            <div class="info-item">
                                <span>检测时间</span>
                                <span>{create_time_formatted}</span>
                            </div>
                            <div class="info-item">
                                <span>检测类型</span>
                                <span>{detection_type}</span>
                            </div>
                            <div class="info-item">
                                <span>检测模式</span>
                                <span>{detection_mode}</span>
                            </div>
                        </div>
                    </div>
                    
                    <div class="info-section">
                        <h4>📍 数据来源</h4>
                        <div class="info-grid">
                            <div class="info-item">
                                <span>省份</span>
                                <span>{province}</span>
                            </div>
                            <div class="info-item">
                                <span>城市</span>
                                <span>{city}</span>
                            </div>
                            <div class="info-item">
                                <span>联系电话</span>
                                <span>{phone_num}</span>
                            </div>
                        </div>
                    </div>
                    
                    <div class="info-section">
                        <h4>📂 检测数据</h4>
                        <div class="data-files">
'''
        
        # 添加数据文件
        for data_file in data_files:
            file_type = data_file.get('type', '未知')
            file_key = data_file.get('fileKey', '未知')
            file_icon = '📝' if file_type == 'TEXT' else '🎵' if file_type == 'AUDIO' else '🖼️' if file_type == 'IMAGE' else '📹' if file_type == 'VIDEO' else '📄'
            
            html += f'''
                            <div class="data-file">
                                <span>{file_icon} {file_type}</span>
                                <span>{file_key}</span>
                            </div>
'''
        
        html += f'''
                        </div>
                    </div>
                    
                    <div class="info-section">
                        <h4>🔬 风险分析</h4>
                        <div class="info-grid">
                            <div class="info-item">
                                <span>风险类别</span>
                                <span>{category}</span>
                            </div>
                            <div class="info-item">
                                <span>置信度</span>
                                <span>{confidence_percent}%</span>
                            </div>
                        </div>
                        
                        <div class="analysis-section">
                            <div class="analysis-overall">
                                {overall_analysis}
                            </div>
                            
                            <h4>关键特征点</h4>
                            <div class="feature-points">
'''
        
        # 添加特征点
        for point in feature_points:
            keyword = point.get('keyword', '未知')
            description = point.get('description', '无描述')
            
            html += f'''
                                <div class="feature-point">
                                    <span class="feature-keyword">🔑 {keyword}</span>
                                    <span>{description}</span>
                                </div>
'''
        
        html += f'''
                            </div>
                        </div>
                    </div>
                    
                    <div class="info-section">
                        <h4>⚡ 处理建议</h4>
                        <div class="suggestions-section">
'''
        
        # 添加建议
        for suggestion in suggestions:
            html += f'''
                            <div class="suggestion-item">
                                <span>✅</span>
                                <span>{suggestion}</span>
                            </div>
'''
        
        html += f'''
                        </div>
                    </div>
                </div>
            </div>
'''
    
    # 添加页脚和JavaScript
    html += f'''
        </div>
    </div>
    
    <footer>
        <p>© {datetime.now().year} OmniGuard 风险检测系统 - 保护您的数字安全</p>
    </footer>
    
    <script>
        // 切换结果卡片展开/折叠
        function toggleResult(header) {{
            const content = header.nextElementSibling;
            header.classList.toggle('active');
            content.classList.toggle('active');
        }}
        
        // 过滤结果
        const filterButtons = document.querySelectorAll('.filter-btn');
        const resultCards = document.querySelectorAll('.result-card');
        
        filterButtons.forEach(button => {{
            button.addEventListener('click', () => {{
                // 更新按钮状态
                filterButtons.forEach(btn => btn.classList.remove('active'));
                button.classList.add('active');
                
                // 过滤结果
                const filter = button.getAttribute('data-filter');
                resultCards.forEach(card => {{
                    if (filter === 'all' || card.getAttribute('data-risk') === filter) {{
                        card.style.display = 'block';
                    }} else {{
                        card.style.display = 'none';
                    }}
                }});
            }});
        }});
        
        // 默认展开第一个结果
        if (resultCards.length > 0) {{
            const firstHeader = resultCards[0].querySelector('.result-header');
            const firstContent = resultCards[0].querySelector('.result-content');
            firstHeader.classList.add('active');
            firstContent.classList.add('active');
        }}
    </script>
</body>
</html>
'''
    
    return html


def test_generate_report():
    """测试报告生成函数"""
    try:
        with open('data.json', 'r', encoding='utf-8') as f:
            test_data = json.load(f)

        # 生成报告内容
        report_content = generate_detection_report(test_data)

        # 打印前200个字符用于快速验证
        print("[测试输出片段]\n" + report_content[:200] + "...")

        # 保存完整报告
        with open('detection_report.html', 'w', encoding='utf-8') as f:
            f.write(report_content)
        print("\n✅ 测试成功！完整报告已保存为 detection_report.html")

    except FileNotFoundError:
        print("❌ 错误：未找到 data.json 文件")
    except json.JSONDecodeError:
        print("❌ 错误：data.json 文件格式不正确")

def start_task(parameters: dict) -> dict:
    # 生成报告内容
    report_content = generate_detection_report(parameters)
    # 保存完整报告
    report_file_path = './temp/detection_report.html'
    with open(report_file_path, 'w', encoding='utf-8') as f:
        f.write(report_content)
    print("\n✅ 测试成功！完整报告已保存为 detection_report.html")
    
    # 生成唯一文件名并上传到OBS
    timestamp = datetime.now().strftime("%Y-%m-%d_%H-%M-%S_%f")
    file_key = f"report/{timestamp}.html"
    
    # 上传HTML文件到OBS，设置正确的内容类型
    upload_to_obs(obs_bucket_name, file_key, report_file_path, content_type="text/html")
    
    # 返回文件键和URL
    return {"fileKey": file_key, "url": get_url_from_obs(file_key)}