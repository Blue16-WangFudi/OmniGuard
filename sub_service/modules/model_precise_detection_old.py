import json
from langchain.prompts import ChatPromptTemplate, HumanMessagePromptTemplate
from langchain.prompts import ChatPromptTemplate
from langchain.chat_models import ChatOpenAI
from langchain.schema.output_parser import StrOutputParser
from langchain.schema.messages import HumanMessage, SystemMessage
from obs_operation import *
from config import *
from langchain_core.output_parsers import JsonOutputParser, PydanticOutputParser
from typing import List, Optional
from pydantic import BaseModel, Field
from langchain_core.utils.function_calling import convert_to_openai_function

model = ChatOpenAI(
    api_key=qwen_api_key,
    base_url=qwen_base_url,
    model="qwen-turbo",
)


# 定义数据结构模型
class FeaturePoint(BaseModel):
    keyword: str = Field(..., description="检测到的关键特征点")
    description: str = Field(..., description="该特征点的详细说明")


class AnalysisDetail(BaseModel):
    overall: str = Field(..., description="整体分析总结")
    featurePoints: List[FeaturePoint] = Field(..., description="特征点分析列表")


class DetectionResult(BaseModel):
    confidence: float = Field(..., ge=0.0, le=1.0, description="检测结果置信度，范围0.0-1.0")
    category: str = Field(None, description="分类标签，未检测到则为空")
    analysis: AnalysisDetail = Field(None, description="详细分析结果")
    suggestions: List[str] = Field(None, description="处理建议列表")

parser = PydanticOutputParser(pydantic_object=DetectionResult)

def start_task(parameters: dict) -> dict:
    # 下载分类数据
    for key in parameters["categories"]:
        parameters['categories'][key] = get_str_from_obs(parameters["categories"][key])

    # 下载规则数据
    for key in parameters["rules"]:
        parameters['rules'][key] = get_str_from_obs(parameters["rules"][key])

    result = detect_content(parameters["systemTemplate"], parameters["featureResults"], parameters["rules"],
                            parameters["categories"], parameters["jsonTemplate"], parameters["type"])

    return result


def detect_content(
        system_prompt: str,
        feature_results: list,
        rules: dict,
        categories: dict,
        json_template: dict,
        analysis_type: str = "RISK"  # 可选值："risk" 或 "ai"
) -> dict:
    """
    合并后的内容检测函数

    :param analysis_type: 检测类型，可选 "RISK"（风险检测）或 "AI"（AI检测）
    :其他参数保持与原函数一致
    """
    # ========== 内置提示模板 ==========
    if analysis_type == "RISK":
        # 风险检测模板
        analysis_prompt = ChatPromptTemplate.from_messages([
            SystemMessage(content=system_prompt),
            HumanMessagePromptTemplate.from_template("""
                根据以下特征对给定的多模态数据进行风险分析：
                特征列表：{feature_results}
                检测规则：{rules}

                请逐步分析并说明风险判断依据
            """)
        ])

        # 共用响应模板
        json_response_prompt = ChatPromptTemplate.from_messages([
            SystemMessage(content=system_prompt + "，现在你已经对数据进行了详尽的分析，现在需要生成结构化检测结果"),
            HumanMessagePromptTemplate.from_template("""
                   {analysis_result}
                   可用分类：{categories}

                   要求：
                   1. confidence：置信度（0.000-1.000），越大表示风险越大
                   2. category：如果存在风险，该项目为最匹配的分类标签；如果不存在风险，则该项目为空。
                   3. analysis：如果存在风险，则输出该项目，该项目包括overall（总体分析）、featurePoints（分析要点构成的list，每一个成员为一个dict，每一个成员均包括keyword和description）
                   4. suggestions（一些建议点构成的list）；如果不存在风险，则该项目为空
                   
                   请确保：
                   - JSON的键的名称与结构和值的类型严格符合《模板》和《示例格式》要求
                   - 不需要任何解释说明
                   - 直接输出合法JSON，无需代码块包裹
                   
                   下面是示例格式：
                   {json_template}
               """)
        ])
    elif analysis_type == "AI":
        # AI检测模板
        analysis_prompt = ChatPromptTemplate.from_messages([
            SystemMessage(content=system_prompt),
            HumanMessagePromptTemplate.from_template("""
                根据以下特征对给定的多模态数据进行AI检测，判定内容是否是由生成式人工智能生成的：
                
                特征列表：{feature_results}
                检测规则：{rules}

                请逐步分析并说明判断依据
            """)
        ])
        # 共用响应模板
        json_response_prompt = ChatPromptTemplate.from_messages([
            SystemMessage(content=system_prompt + "，现在你已经对数据进行了详尽的分析，现在需要生成结构化检测结果"),
            HumanMessagePromptTemplate.from_template("""
                            根据分析结果生成合规的JSON响应：
                            严格遵循以下格式要求：
                            {format_instructions}
                        
                            分析结论：{analysis_result}
                            可用分类：{categories}
                           
                           要求：
                           1. confidence：置信度（0.000-1.000），越大表示内容为AI的概率越大
                           2. category：如果认为是AI生成的，该项目为最匹配的分类标签；如果认为该内容不是由AI生成的，则该项目为空。
                           3. analysis：如果认为是AI生成的，则输出该项目，该项目包括overall（总体分析）、featurePoints（分析要点构成的list，每一个成员为一个dict，均包括keyword和description）
                           4. suggestions（一些建议点构成的list）；如果不认为是AI生成的，则该项目为空
                           
                           请确保：
                           - JSON的键的名称与结构和值的类型严格符合《模板》和《示例格式》要求
                           - 不需要任何解释说明
                           - 直接输出合法JSON，无需代码块包裹
                           
                       """)
        ])
    else:
        raise ValueError("analysis_type 必须是 'risk' 或 'ai'")

    # ========== 执行流程 ==========
    # 第一阶段：特征分析
    # 提取每个feature_result中的type和feature字段
    processed_features = [
        {"type": item["type"], "feature": item["feature"]}
        for item in feature_results
    ]

    analysis_chain = analysis_prompt | model | StrOutputParser()
    analysis_result = analysis_chain.invoke({
        # 将处理后的特征列表转换为JSON字符串
        "feature_results": json.dumps(processed_features, indent=2, ensure_ascii=False),
        # 保持原有rules参数不变
        "rules": json.dumps(rules, indent=2, ensure_ascii=False)
    })

    # 第二阶段
    # ========== 第二阶段的链式处理 ==========
    # 构建结构化响应生成链
    json_chain = (
            {
                "analysis_result": lambda x: x["analysis_result"],
                "categories": lambda x: json.dumps(x["categories"], ensure_ascii=False),
                "format_instructions": lambda _: parser.get_format_instructions()  # 注入格式指令
            }
            | json_response_prompt
            | model.bind(response_format={"type": "json_object"})  # 绑定JSON响应格式
            | parser  # 直接使用Pydantic解析器
    )

    try:
        # 执行结构化生成链
        parsed_result = json_chain.invoke({
            "analysis_result": analysis_result,
            "categories": categories
        })

        # 转换为字典并添加检测类型
        result_dict = parsed_result.dict()
        result_dict["detection_type"] = analysis_type

        return result_dict

    except Exception as e:  # 捕获更广泛的解析异常
        return {
            "confidence": 0.0,
            "category": "Unknown",
            "analysis": analysis_result,
            "error": f"Parsing failed: {str(e)}",
            "detection_type": analysis_type
        }


    '''
    # 第二阶段：生成响应
    # 修改后的代码
    json_chain = (
            {
                "analysis_result": lambda x: x["analysis_result"],
                "categories": lambda x: json.dumps(x["categories"], indent=2, ensure_ascii=False),
                "json_template": lambda x: json.dumps(x["json_template"], indent=2, ensure_ascii=False)
            }
            | json_response_prompt
            | model.bind(response_format={"type": "json_object"})  # 确保模型输出 JSON 格式
            | JsonOutputParser()  # 使用结构化解析器
    )

    try:
        json_response = json_chain.invoke({
            "analysis_result": analysis_result,
            "categories": categories,  # 保持原始对象，在 chain 内部处理序列化
            "json_template": json_template
        })
        json_response["detection_type"] = analysis_type  # 添加检测类型标识
        return json_response
    except json.JSONDecodeError as e:
        return {
            "confidence": 0.0,
            "category": "Unknown",
            "analysis": analysis_result,
            "error": str(e),
            "detection_type": analysis_type
        }
    
    
    '''


