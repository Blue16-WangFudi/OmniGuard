import json
from langchain.prompts import ChatPromptTemplate
from langchain.chat_models import ChatOpenAI
from langchain.schema.output_parser import StrOutputParser
from langchain.schema.messages import HumanMessage, SystemMessage

from config import *

model = ChatOpenAI(
    api_key=qwen_api_key,
    base_url=qwen_base_url,
    model="qwen-plus",
)

def start_task(parameters: dict) -> dict:
    """
    风险点摘要任务入口函数
    
    参数:
    - parameters: 包含任务参数的字典
    
    返回:
    - 包含检测结果的字典
    """
    try:
        # 构建完整提示词(需要转成str！)
        user_prompt = parameters['user_prompt']\
            .replace('${feature_analyse}', parameters['feature_analyse'])\
            .replace('${category}', str(parameters['category']))\
            .replace('${json_schema}', str(parameters['json_schema']))
        
        # 调用大模型并处理输出格式
        max_retries = 3  # 最大重试次数
        retry_count = 0
        
        while retry_count < max_retries:
            try:
                # 构建提示
                messages = [
                    SystemMessage(content=parameters['system_prompt']),
                    HumanMessage(content=user_prompt)
                ]
                
                # 如果是重试，添加格式修正提示
                if retry_count > 0:
                    correction_prompt = f"上一次输出的结果格式有误，请修正输出格式。错误信息：{last_error}\n原始输出：{last_result}\n请确保输出是有效的JSON格式，值类型严格符合模板要求，不需要任何解释说明，直接输出合法JSON，无需代码块包裹。"
                    messages.append(HumanMessage(content=correction_prompt))
                
                # 调用模型
                prompt = ChatPromptTemplate.from_messages(messages)
                chain = prompt | model | StrOutputParser()
                result = chain.invoke({})
                
                # 尝试解析JSON
                parsed_result = json.loads(result)
                return {"summary":parsed_result}
                
            except json.JSONDecodeError as e:
                last_error = str(e)
                last_result = result
                retry_count += 1
                logging.warning(f"第{retry_count}次重试：模型输出格式无效。错误：{last_error}")
                
                # 如果达到最大重试次数，返回错误信息
                if retry_count >= max_retries:
                    return {
                        "fileKey": parameters.get("fileKey", ""),
                        "type": parameters.get("type", "FAST_DETECT"),
                        "error": f"达到最大重试次数({max_retries})，模型仍未输出有效JSON格式",
                        "last_error": last_error,
                        "last_result": last_result
                    }


    except Exception as e:
        logging.error(f"快速检测任务失败: {str(e)}")
        return {
            "fileKey": parameters.get("fileKey", ""),
            "type": parameters.get("type", "FAST_DETECT"),
            "error": str(e)
        }