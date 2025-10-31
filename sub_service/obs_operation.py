import os
import traceback
from typing import Optional, Callable
from obs import ObsClient, CompleteMultipartUploadRequest, CompletePart
from config import obs_ak, obs_sk, obs_server, obs_endpoint

# 创建OBS客户端实例
obs_client = ObsClient(access_key_id=obs_ak,
                       secret_access_key=obs_sk,
                       server=obs_server)


def upload_to_obs(bucket_name: str,
                  object_key: str,
                  file_path: str,
                  content_type: Optional[str] = None,
                  progress_callback: Optional[Callable[[int, int], None]] = None) -> dict:
    """
    分片上传文件到OBS存储桶

    参数:
    - bucket_name: 目标存储桶名称
    - object_key: 对象在桶中的路径/名称
    - file_path: 本地文件路径
    - content_type: 文件MIME类型，自动检测时可不传
    - progress_callback: 上传进度回调函数（已上传字节数, 总字节数）

    返回:
    - 包含上传结果的字典
    """

    try:
        # 验证文件存在
        if not os.path.exists(file_path):
            raise FileNotFoundError(f"本地文件 {file_path} 不存在")

        # 自动检测MIME类型
        if not content_type:
            from mimetypes import guess_type
            content_type, _ = guess_type(file_path)
            content_type = content_type or 'application/octet-stream'

        # 初始化分片上传
        init_resp = obs_client.initiateMultipartUpload(bucket_name, object_key, contentType=content_type)
        if init_resp.status >= 300:
            return {"status": "error", "message": "初始化分片失败", "details": init_resp}

        upload_id = init_resp.body["uploadId"]
        file_size = os.path.getsize(file_path)
        part_size = 10 * 1024 * 1024  # 10MB分片
        parts = []
        offset = 0
        part_number = 1

        # 上传分片
        while offset < file_size:
            current_part_size = min(part_size, file_size - offset)

            # 上传单个分片
            upload_resp = obs_client.uploadPart(
                bucket_name,
                object_key,
                part_number,
                upload_id,
                file_path,
                isFile=True,
                partSize=current_part_size,
                offset=offset
            )

            if upload_resp.status >= 300:
                obs_client.abortMultipartUpload(bucket_name, object_key, upload_id)
                return {"status": "error", "message": f"分片 {part_number} 上传失败", "details": upload_resp}

            # 记录分片信息
            parts.append(CompletePart(part_number, upload_resp.body.etag))

            # 更新进度
            if progress_callback:
                progress_callback(offset + current_part_size, file_size)

            offset += current_part_size
            part_number += 1

        # 完成分片上传
        complete_request = CompleteMultipartUploadRequest(parts=parts)
        complete_resp = obs_client.completeMultipartUpload(bucket_name, object_key, upload_id, complete_request)

        if complete_resp.status < 300:
            return {
                "status": "success",
                "location": f"{obs_endpoint}/{bucket_name}/{object_key}",
                "etag": complete_resp.body.etag,
                "request_id": complete_resp.requestId
            }
        return {"status": "error", "message": "分片合并失败", "details": complete_resp}

    except Exception as e:
        # 异常处理
        error_info = traceback.format_exc()
        print(f"上传发生异常: {error_info}")
        return {"status": "exception", "message": str(e), "traceback": error_info}

def get_str_from_obs(fileKey: str,
                     progress_callback: Optional[Callable[[int, int, int], None]] = None) -> Optional[str]:
    """
    从华为云OBS获取指定对象的文本内容

    参数:
    fileKey: OBS对象路径（如："resources/risk.txt"）
    progress_callback: 可选进度回调函数，格式为 def callback(transferred, total, seconds)

    返回:
    成功返回文本内容字符串，失败返回None
    """
    # 新增类型检查：如果不是字符串，直接转字符串返回
    if not isinstance(fileKey, str):
        return str(fileKey)
    fileKey = clean_invisible_chars(fileKey)
    if not fileKey:  # 处理空字符串情况
        return fileKey
    first_char = fileKey[0]
    if not (('A' <= first_char <= 'Z') or ('a' <= first_char <= 'z')):
        return fileKey

    try:
        # 发起获取对象请求
        response = obs_client.getObject(
            bucketName="omniguard",
            objectKey=fileKey,
            progressCallback=progress_callback
        )

        # 处理响应
        if response.status < 300:
            content = bytearray()
            stream = response.body.response

            try:
                while True:
                    chunk = stream.read(65536)  # 每次读取64KB
                    if not chunk:
                        break
                    content.extend(chunk)
                return content.decode('utf-8')
            finally:
                stream.close()
        else:
            print(f'请求失败 [状态码: {response.status}]')
            print(f'RequestID: {response.requestId}')
            print(f'错误代码: {response.errorCode}')
            print(f'错误信息: {response.errorMessage}')
            return None

    except Exception as e:
        print(f'发生异常: {str(e)}')
        return None
    finally:
        # 确保客户端连接关闭
        obs_client.close()


def get_url_from_obs(fileKey: str) -> str:
    fileKey = clean_invisible_chars(fileKey)
    if not fileKey:  # 处理空字符串情况
        return fileKey
    first_char = fileKey[0]
    if not (('A' <= first_char <= 'Z') or ('a' <= first_char <= 'z')):
        return fileKey
    return f"https://{obs_endpoint}/{fileKey}"


import re

def clean_invisible_chars(text):
    """
    清除字符串中的零宽度字符和其他不可见字符。

    参数:
    text (str): 需要清理的字符串。

    返回:
    str: 清理后的字符串。
    """
    # 定义正则表达式，匹配零宽度字符和其他不可见字符
    invisible_chars = re.compile(
        r'[\u200b\u200c\u200d\u200e\u200f\ufeff\u202a\u202b\u202c\u202d\u202e\u2060\u2061\u2062\u2063\u2064]'
    )
    # 使用正则表达式替换这些字符为空字符串
    cleaned_text = invisible_chars.sub('', text)
    return cleaned_text

