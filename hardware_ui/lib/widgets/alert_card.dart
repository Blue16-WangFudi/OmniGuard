import 'package:flutter/material.dart';
import '../models/alert_info.dart';

class AlertCard extends StatelessWidget {
  final AlertInfo alert;

  const AlertCard({super.key, required this.alert});

  @override
  Widget build(BuildContext context) {
    Color alertColor;
    IconData alertIcon;
    
    switch(alert.type) {
      case '高危设备操作记录':
        alertColor = Colors.orange;
        alertIcon = Icons.warning_amber;
        break;
      case '未授权人员闯入':
        alertColor = Colors.red;
        alertIcon = Icons.no_accounts;
        break;
      case '危险动作告警':
        alertColor = Colors.blue;
        alertIcon = Icons.dangerous;
        break;
      default:
        alertColor = Colors.yellow;
        alertIcon = Icons.error;
    }
    
    return Container(
      margin: const EdgeInsets.only(bottom: 16),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: Colors.grey[850],
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: alertColor.withOpacity(0.5)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(alertIcon, color: alertColor),
              const SizedBox(width: 8),
              Text(
                alert.type,
                style: TextStyle(color: alertColor, fontWeight: FontWeight.bold),
              ),
            ],
          ),
          const SizedBox(height: 8),
          Text(
            '${alert.getFormattedTime()} ${alert.area}',
            style: const TextStyle(color: Colors.white70, fontSize: 12),
          ),
          const SizedBox(height: 4),
          Text(
            '操作人：${alert.operator}',
            style: const TextStyle(color: Colors.white),
          ),
          const SizedBox(height: 4),
          Text(
            '操作时长：${alert.duration}',
            style: const TextStyle(color: Colors.white),
          ),
        ],
      ),
    );
  }
}