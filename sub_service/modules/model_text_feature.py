import json
from langchain.embeddings import OpenAIEmbeddings
from langchain.vectorstores import Chroma
from langchain.schema import Document
from langchain.prompts import ChatPromptTemplate
from langchain.chat_models import ChatOpenAI
from langchain.schema.output_parser import StrOutputParser
from langchain.schema.messages import HumanMessage, SystemMessage
from obs_operation import get_str_from_obs, get_url_from_obs

from config import *

model = ChatOpenAI(
    api_key=qwen_api_key,
    base_url=qwen_base_url,
    model="qwen-plus",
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
    使用RAG技术提取文本特征
    
    参数:
    - rules: 规则字典，包含提取特征的规则
    - data: 需要分析的文本数据
    
    返回:
    - 提取的特征结果
    """
    try:
        # 获取TEXT类型的规则
        if 'TEXT' not in rules:
            return "未找到TEXT类型的规则"
        
        # 将规则按行分割，创建文档列表用于RAG
        rule_lines = rules['TEXT'].strip().split('\n')
        documents = []
        rules_content = []
        for i, line in enumerate(rule_lines):
            if line.strip():  # 忽略空行
                content = line.strip()
                rules_content.append(content)
                documents.append(Document(
                    page_content=content,
                    metadata={"source": f"rule_{i}", "index": i}
                ))
        
        if not documents:
            return "规则文件为空"
        
        try:
            
            # 计算规则内容的哈希值
            import hashlib
            import os
            rules_hash = hashlib.md5(''.join(sorted(rules_content)).encode()).hexdigest()
            persist_directory = os.path.join(os.path.dirname(__file__), 'cache', f'rules_{rules_hash}')
            
            # 检查是否存在缓存的向量存储
            if os.path.exists(persist_directory):
                vectorstore = Chroma(persist_directory=persist_directory, embedding_function=embeddings)
            else:
                # 创建新的向量存储并持久化
                vectorstore = Chroma.from_documents(
                    documents=documents,
                    embedding=embeddings,
                    persist_directory=persist_directory
                )
                vectorstore.persist()
            
            # 使用相似度搜索找到最相关的规则
            retriever = vectorstore.as_retriever(search_kwargs={"k": 5})
            relevant_rules = retriever.get_relevant_documents(data)
            
            # 提取相关规则内容
            matched_rules = [doc.page_content for doc in relevant_rules]
            rules_text = "\n".join(matched_rules)
            
            return rules_text
            
        except Exception as e:
            logging.error(f"向量检索过程中发生错误: {str(e)}")
            return f"特征提取失败: 向量检索错误 - {str(e)}"
        
    except Exception as e:
        logging.error(f"特征提取过程中发生错误: {str(e)}")
        return f"特征提取失败: {str(e)}"


def start_task(parameters: dict) -> dict:
    """
    处理文本特征提取任务
    
    参数:
    - parameters: 包含任务参数的字典
    
    返回:
    - 包含提取特征的结果字典
    """
    try:
        # 下载文本数据
        data = get_str_from_obs(parameters["fileKey"])
        
        # 获取特征规则
        feature_rules = {}
        # 处理rules字段，获取规则文件内容
        if "rules" in parameters:
            feature_rules["TEXT"] = get_str_from_obs(parameters["rules"])
        # 兼容features字段处理方式
        elif "features" in parameters:
            for key in parameters["features"]:
                feature_rules[key] = get_str_from_obs(parameters["features"][key])
        
        # 使用RAG技术匹配规则
        matched_rules = get_features(feature_rules, data)
        
        # 构建用户提示词
        user_prompt = parameters["user_prompt"]
        # 使用type字段替代object.type
        data_type = parameters.get("type", "TEXT")
        user_prompt = user_prompt.replace("${DataType}", data_type)
        user_prompt = user_prompt.replace("${Rules}", matched_rules)
        user_prompt = user_prompt.replace("${Data}", data)
        
        # 调用大模型进行特征提取
        prompt = ChatPromptTemplate.from_messages([
            SystemMessage(content=parameters["system_prompt"]),
            HumanMessage(content=user_prompt)
        ])
        
        chain = prompt | model | StrOutputParser()
        result = chain.invoke({})
        
        # 构建返回结果
        return_dict = {
            "fileKey": parameters["fileKey"],
            "type": data_type,
            "feature": result
        }
        
        return return_dict
    except Exception as e:
        logging.error(f"文本特征提取任务失败: {str(e)}")
        # 获取type字段，与正常流程保持一致
        data_type = parameters.get("type", "TEXT")
        return {
            "fileKey": parameters.get("fileKey", ""),
            "type": data_type,
            "feature": f"处理失败: {str(e)}",
            "error": str(e)
        }

