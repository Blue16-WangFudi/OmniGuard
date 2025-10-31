import logging

from send_message import send_message
from status_utils import *
from config import *
from dto_classes import *


def register_status(ws):
    count = 0
    report_interval_sec = int(report_interval)  # 确保转换为整数
    while True:
        count += 1
        loop_start = time.monotonic()  # 记录循环开始时间

        # 生成 ServerInfo 和发送消息的逻辑
        logging.debug(f"#{count}: Fetch current server info from device...")
        server_info = ServerInfo(server_id, server_name, 1.21, 2650, SystemInfo(network_adapter), capability_dict)
        logging.debug(f"#{count}: Sending info to server...")
        send_message(ws, MsgType.HANDSHAKE_REQUEST, server_info.to_dict())
        logging.debug(f"#{count}: Transfer serverInfo successfully.")

        # 计算耗时并调整等待时间
        time_used = time.monotonic() - loop_start
        remaining_time = report_interval_sec - time_used

        if remaining_time > 0:
            logging.debug(f"#{count}: Wait {remaining_time:.2f} seconds...")
            time.sleep(remaining_time)
        else:
            logging.debug(f"#{count}: Time used exceeds interval, proceeding immediately.")
