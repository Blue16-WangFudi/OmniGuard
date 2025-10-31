import json
import logging

from config import *
from openai import OpenAI
from obs_operation import *
from langchain.embeddings import OpenAIEmbeddings
from langchain.vectorstores import Chroma
from langchain.schema import Document
from langchain.prompts import ChatPromptTemplate
from langchain.chat_models import ChatOpenAI
from langchain.schema.output_parser import StrOutputParser
from langchain.schema.messages import HumanMessage, SystemMessage
from obs_operation import get_str_from_obs, get_url_from_obs

from config import *

client = OpenAI(
    api_key=qwen_api_key,
    base_url=qwen_base_url,  # 必须使用兼容模式端点
)

# model = ChatOpenAI(
#     api_key=ollama_api_key,
#     base_url=ollama_base_url,
#     model="qwen3:0.6b",
# )


# 初始化 OpenAIEmbeddings
embeddings = OpenAIEmbeddings(
    api_key=chatglm_api_key,
    base_url=chatglm_base_url,
    model="embedding-3"
)


def get_features(rules: dict, data: str) -> str:
    """
    使用RAG技术提取特征
    
    参数:
    - rules: 规则字典，包含提取特征的规则
    - data: 需要分析的数据（对于图片可以为空字符串）
    
    返回:
    - 提取的特征结果
    """
    # 获取规则类型
    rule_type = "IMAGE" if "IMAGE" in rules else "TEXT"
    if rule_type not in rules:
        return f"未找到{rule_type}类型的规则"
    
    # 将规则按行分割，创建文档列表用于RAG
    rule_lines = rules[rule_type].strip().split('\n')
    documents = []
    for i, line in enumerate(rule_lines):
        if line.strip():  # 忽略空行
            documents.append(Document(page_content=line.strip(), metadata={"source": f"rule_{i}", "index": i}))
    
    # 创建向量存储
    if not documents:
        return "规则文件为空"
    
    try:
        # 创建Chroma向量数据库
        vectorstore = Chroma.from_documents(documents=documents, embedding=embeddings)
        
        # 对于图片处理，直接返回所有规则；对于文本，使用相似度搜索
        if data == "" and rule_type == "IMAGE" or rule_type == "AUDIO" or rule_type == "VIDEO":
            # 图片处理时直接返回所有规则
            matched_rules = [doc.page_content for doc in documents]
        else:
            # 文本处理时使用相似度搜索
            retriever = vectorstore.as_retriever(search_kwargs={"k": 5})
            relevant_rules = retriever.get_relevant_documents(data)
            matched_rules = [doc.page_content for doc in relevant_rules]
        
        rules_text = "\n".join(matched_rules)
        
        return rules_text
    except Exception as e:
        logging.error(f"RAG处理过程中发生错误: {str(e)}")
        return f"特征提取失败: {str(e)}"


def start_task(parameters: dict) -> dict:
    """
    处理图片特征提取任务
    
    参数:
    - parameters: 包含任务参数的字典
    
    返回:
    - 包含提取特征的结果字典
    """
    try:
        # 获取图片URL
        image_url = get_url_from_obs(parameters["fileKey"])
        
        # 获取特征规则
        feature_rules = {}
        # 处理rules字段，获取规则文件内容
        if "rules" in parameters:
            feature_rules["IMAGE"] = get_str_from_obs(parameters["rules"])
        # 兼容features字段处理方式
        elif "features" in parameters:
            for key in parameters["features"]:
                feature_rules[key] = get_str_from_obs(parameters["features"][key])
        
        # 使用RAG技术匹配规则
        matched_rules = get_features(feature_rules, "")
        
        # 构建用户提示词
        user_prompt = parameters["user_prompt"]
        # 使用type字段替代object.type
        data_type = parameters.get("type", "音频文件")
        user_prompt = user_prompt.replace("${DataType}", data_type)
        user_prompt = user_prompt.replace("${Rules}", matched_rules)
        user_prompt = user_prompt.replace("${Data}", "数据参见音频")
                
        # 构建符合Omni接口规范的消息结构
        messages = [
            {
                "role": "system",
                "content": [{"type": "text", "text": parameters['system_prompt']}]
            },
            {
                "role": "user",
                "content": [
                    {
                        "type": "input_audio",
                        "input_audio": {
                            "data": get_url_from_obs(parameters['fileKey']),
                            "format": "auto"  # 自动检测音频格式
                        }
                    },
                    {
                        "type": "text",
                        "text": user_prompt
                    }
                ]
            }
        ]

        # 调用最新Omni模型（关键参数设置）
        completion = client.chat.completions.create(
                model="qwen-omni-turbo",
                messages=messages,
                # modalities=["text"],  # 必须显式声明输出模态
                stream=True,  # 必须启用流式传输
                stream_options={"include_usage": True}  # 包含用量信息
        )

            # 处理流式响应
        full_response = []
        try:
            for chunk in completion:
                if chunk.choices and chunk.choices[0].delta.content:
                    full_response.append(chunk.choices[0].delta.content)
        except:
            print(logging.error("处理流式响应时发生异常"))

        response_text = "".join(full_response)
            
        # 构建返回结果
        return_dict = {
            "fileKey": parameters["fileKey"],
            "type": data_type,
            "feature": response_text
        }
        return return_dict
    except Exception as e:
        logging.error(f"图片特征提取任务失败: {str(e)}")
        # 获取type字段，与正常流程保持一致
        data_type = parameters.get("type", "IMAGE")
        return {
            "fileKey": parameters.get("fileKey", ""),
            "type": data_type,
            "feature": f"处理失败: {str(e)}",
            "error": str(e)
        }

