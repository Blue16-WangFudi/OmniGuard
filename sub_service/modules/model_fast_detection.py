import json
import re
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

# 初始化 OpenAIEmbeddings
embeddings = OpenAIEmbeddings(
    api_key=chatglm_api_key,
    base_url=chatglm_base_url,
    model="embedding-3"
)


def get_categories(categories: dict, feature_text: str) -> str:
    """
    使用RAG技术匹配相关分类
    
    参数:
    - categories: 分类字典，包含分类名称和对应的解释
    - feature_text: 需要分析的特征文本
    
    返回:
    - 匹配到的分类描述
    """
    try:
        # 参数验证
        if not categories or not feature_text:
            return "分类字典或特征文本为空"

        # 预处理分类名称
        cleaned_categories = {re.sub(r'\u200b', '', k): re.sub(r'\u200b', '', v) for k, v in categories.items()}
        
        # 构建文档列表用于RAG
        documents = []
        categories_content = []
        for category_name, obs_path in cleaned_categories.items():
            try:
                explanation = get_str_from_obs(obs_path)
                if explanation and explanation.strip():  # 增加空值检查
                    content = explanation.strip()
                    categories_content.append(content)
                    documents.append(Document(
                        page_content=content,
                        metadata={"category": category_name, "source": obs_path}
                    ))
            except Exception as e:
                logging.warning(f"获取分类说明失败 - {category_name}: {str(e)}")
                continue
        
        if not documents:
            return "未找到有效的分类说明"
        
        try:

            
            # 计算分类内容的哈希值
            import hashlib
            import os
            categories_hash = hashlib.md5(''.join(sorted(categories_content)).encode()).hexdigest()
            persist_directory = os.path.join(os.path.dirname(__file__), 'cache', f'categories_{categories_hash}')
            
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
            
            # 检索最相关的分类，增加相似度阈值
            # retriever = vectorstore.as_retriever(
            #     search_type="similarity_score_threshold",
            #     search_kwargs={
            #         "k": 3,
            #         "score_threshold": 0.1  # 设置相似度阈值
            #     }
            # )
            retriever = vectorstore.as_retriever(search_kwargs={"k": 5})
            
            relevant_categories = retriever.get_relevant_documents(feature_text)
            
            if not relevant_categories:
                return "未找到相似度足够高的分类"
            
            # 构建分类描述，按相似度排序
            matched_categories = []
            for doc in relevant_categories:
                category_info = f"{doc.metadata['category']}: {doc.page_content}"
                matched_categories.append(category_info)
            
            return "\n".join(matched_categories)
            
        except Exception as e:
            logging.error(f"向量检索过程中发生错误: {str(e)}")
            return f"分类匹配失败: 向量检索错误 - {str(e)}"
        
    except Exception as e:
        logging.error(f"分类匹配过程中发生错误: {str(e)}")
        return f"分类匹配失败: {str(e)}"


def start_task(parameters: dict) -> dict:
    """
    快速检测任务入口函数
    
    参数:
    - parameters: 包含任务参数的字典
    
    返回:
    - 包含检测结果的字典
    """
    try:
        # 使用RAG技术匹配相关分类
        matched_categories = get_categories(parameters['category'], parameters['feature_analyse'])
        
        # 构建完整提示词
        user_prompt = parameters['user_prompt']\
            .replace('${feature_analyse}', parameters['feature_analyse'])\
            .replace('${category}', matched_categories)
        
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
                return {"category":parsed_result}
                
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