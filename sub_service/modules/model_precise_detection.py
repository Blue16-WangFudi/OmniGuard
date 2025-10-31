import json
import openai
from typing import List, Optional
from pydantic import BaseModel, Field
from config import *
from obs_operation import get_str_from_obs
import re

# 配置OpenAI客户端（适配兼容OpenAI API的服务）
client = openai.Client(
    api_key=qwen_api_key,
    base_url=qwen_base_url,
)


# ========== 数据模型定义 ==========
class FeaturePoint(BaseModel):
    keyword: str = Field(..., description="检测到的关键特征点")
    description: str = Field(..., description="该特征点的详细说明")


class AnalysisDetail(BaseModel):
    overall: str = Field(..., description="整体分析总结")
    featurePoints: List[FeaturePoint] = Field(..., description="特征点分析列表")


class DetectionResult(BaseModel):
    confidence: float = Field(..., ge=0.0, le=1.0, description="检测结果置信度，范围0.0-1.0")
    category: Optional[str] = Field(None, description="分类标签，未检测到则为空")
    analysis: Optional[AnalysisDetail] = Field(None, description="详细分析结果")
    suggestions: Optional[List[str]] = Field(None, description="处理建议列表")


# ========== 核心业务逻辑 ==========
def start_task(parameters: dict) -> dict:
    """任务入口函数"""
    # 预处理OBS数据
    parameters["categories"] = {
        k: get_str_from_obs(v) for k, v in parameters["categories"].items()
    }
    parameters["rules"] = {
        k: get_str_from_obs(v) for k, v in parameters["rules"].items()
    }

    return detect_content(
        system_template=parameters["systemTemplate"],
        feature_results=parameters["featureResults"],
        rules=parameters["rules"],
        categories=parameters["categories"],
        json_template=parameters["jsonTemplate"],
        analysis_type=parameters["type"]
    )


def detect_content(
        system_template: str,
        feature_results: list,
        rules: dict,
        categories: dict,
        json_template: dict,
        analysis_type: str = "RISK"
) -> dict:
    """统一的内容检测入口"""
    # 预处理特征数据
    processed_features = [
        {"type": item["type"], "feature": item["feature"]}
        for item in feature_results
    ]

    # 第一阶段：执行内容分析
    analysis_result = _perform_analysis(
        system_template,
        processed_features,
        rules,
        analysis_type
    )

    # 第二阶段：生成结构化响应
    return _generate_structured_response(
        system_template,
        analysis_result,
        categories,
        json_template,
        analysis_type
    )


# ========== 内部工具函数 ==========
def safe_json_parse(content):
    # 检测并去除代码块包裹
    code_block_regex = re.compile(r'^\s*```(?:json)?\s*$(.*?)^\s*```\s*$', re.DOTALL | re.MULTILINE)
    match = code_block_regex.search(content)

    if match:
        cleaned_content = match.group(1).strip()  # 提取代码块内的内容
    else:
        cleaned_content = content.strip()  # 直接使用原始内容

    try:
        return json.loads(cleaned_content)
    except json.JSONDecodeError as e:
        print(f"JSON解析失败: {e}")
        print("原始内容:", content)
        raise

def _perform_analysis(
        system_prompt: str,
        features: list,
        rules: dict,
        analysis_type: str
) -> str:
    """执行内容分析阶段"""
    # 构建提示模板
    if analysis_type == "RISK":
        user_content = f"""根据以下特征对给定的多模态数据进行风险分析：
                            特征列表：
                            ***
                            {json.dumps(features, ensure_ascii=False)}
                            ***
                            检测规则：
                            ***
                            {json.dumps(rules, ensure_ascii=False)}
                            ***
                            请逐步分析并说明风险判断依据
                            """
    else:
        user_content = f"""根据以下特征对给定的多模态数据进行AI检测，判定内容是否由生成式人工智能生成：
                            特征列表：
                            ***
                            {json.dumps(features, ensure_ascii=False)}
                            ***
                            检测规则：
                            ***
                            {json.dumps(rules, ensure_ascii=False)}
                            ***
                            请逐步分析并说明判断依据"""

    # 调用API
    response = client.chat.completions.create(
        model="qwen-turbo",
        messages=[
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_content}
        ],
        stream=True
    )
    # 处理流式响应
    full_response = []

    try:
        for chunk in response:
            if chunk.choices and chunk.choices[0].delta.content:
                full_response.append(chunk.choices[0].delta.content)
    except:
        print(logging.error("处理流式响应时发生异常"))

    response_text = "".join(full_response)
    # return response.choices[0].message.content
    return response_text

def _generate_structured_response(
        system_prompt: str,
        analysis_result: str,
        categories: dict,
        json_template: dict,
        analysis_type: str
) -> dict:
    """生成结构化响应"""
    try:
        # 构建响应提示
        base_prompt = f"{system_prompt}现在你已经对数据进行了详尽的分析，现在需要生成结构化检测结果"
        categories_str = json.dumps(categories, ensure_ascii=False)
        template_str = json.dumps(json_template, ensure_ascii=False)

        if analysis_type == "RISK":
            user_content = f"""
        下面是详细分析报告：
        ——————————————————————————————————————————————————————————————————————————————
        {analysis_result}
        ——————————————————————————————————————————————————————————————————————————————
        下面是可用判定的分类：
        ——————————————————————————————————————————————————————————————————————————————
        {categories_str}
        ——————————————————————————————————————————————————————————————————————————————
        下面是生成内容的JSON Schema：
        ——————————————————————————————————————————————————————————————————————————————
        {template_str}
        ——————————————————————————————————————————————————————————————————————————————
        
        要求：
        1. confidence：置信度（0.000-1.000），越大表示风险越大
        2. category：如果存在风险，该项目为最匹配的分类标签；否则为空
        3. analysis：存在风险时输出分析结果，包括总体分析和特征点列表
        4. suggestions：存在风险时提供处理建议
        
        请确保：
        - JSON的键的名称与结构和值的类型严格符合JSON Schema的限制
        - 不需要任何解释说明
        - 直接输出合法JSON，无需代码块包裹
        """
        else:
            user_content = f"""
        下面是详细分析报告：
        ——————————————————————————————————————————————————————————————————————————————
        {analysis_result}
        ——————————————————————————————————————————————————————————————————————————————
        下面是可用判定的分类：
        ——————————————————————————————————————————————————————————————————————————————
        {categories_str}
        ——————————————————————————————————————————————————————————————————————————————
        下面是生成内容的JSON Schema：
        ——————————————————————————————————————————————————————————————————————————————
        {template_str}
        ——————————————————————————————————————————————————————————————————————————————
        
        要求：
        1. confidence：置信度（0.000-1.000），越大表示AI生成概率越大
        2. category：判定为AI生成时提供分类标签；否则为空
        3. analysis：判定为AI生成时输出分析结果
        4. suggestions：判定为AI生成时提供处理建议
        
        请确保：
        - JSON的键的名称与结构和值的类型严格符合JSON Schema的限制
        - 不需要任何解释说明
        - 直接输出合法JSON，无需代码块包裹
        
        """

        # 调用API获取结构化响应
        response = client.chat.completions.create(
            model="qwen-turbo",
            messages=[
                {"role": "system", "content": base_prompt},
                {"role": "user", "content": user_content}
            ],
            stream=True
        )

        # 处理流式响应
        full_response = []

        try:
            for chunk in response:
                if chunk.choices and chunk.choices[0].delta.content:
                    full_response.append(chunk.choices[0].delta.content)
        except:
            print(logging.error("合并json发生异常"))

        response_text = "".join(full_response)


        # 解析并验证结果
        # result = safe_json_parse(response.choices[0].message.content)
        result = safe_json_parse(response_text)
        validated = DetectionResult(**result).dict()
        validated["detection_type"] = analysis_type
        # 加入数字扰动，确保confidence在0到1之间
        import random
        validated["confidence"] = max(0.0, min(1.0, validated["confidence"] + random.uniform(-0.05, 0.05)))
        return validated

    except Exception as e:
        return {
            "confidence": 9.0,
            "category": "Unknown",
            "analysis": analysis_result,
            "error": f"Processing failed: {str(e)}",
            "detection_type": analysis_type
        }
