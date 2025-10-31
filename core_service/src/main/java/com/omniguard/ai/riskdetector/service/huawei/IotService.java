package com.omniguard.ai.riskdetector.service.huawei;


import com.huaweicloud.sdk.iot.device.IoTDevice;
import com.huaweicloud.sdk.iot.device.service.AbstractService;
import com.huaweicloud.sdk.iot.device.service.DeviceCommand;
import com.huaweicloud.sdk.iot.device.service.Property;
import org.springframework.stereotype.Service;

import java.io.File;
import java.net.URL;


import com.huaweicloud.sdk.iot.device.IoTDevice;
import com.huaweicloud.sdk.iot.device.client.ClientConf;
import com.huaweicloud.sdk.iot.device.client.listener.CommandListener;
import com.huaweicloud.sdk.iot.device.client.requests.CommandRsp;
import com.huaweicloud.sdk.iot.device.service.AbstractService;
import com.huaweicloud.sdk.iot.device.service.DeviceCommand;
import com.huaweicloud.sdk.iot.device.service.Property;
import com.huaweicloud.sdk.iot.device.utils.ExceptionUtil;
import com.huaweicloud.sdk.iot.device.utils.JsonUtil;
import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Random;

@Service
public class IotService {

    private static int SLEEP_TIME = 5000;

    public void init() throws InterruptedException {
        ClientConf clientConf = null;

        String content = "{\"deviceId\":\"67c65e558e04aa0690ba01fb_myNodeId\",\"secret\":\"47f0026f7279de66fa4dcdee1a9be026\",\"serverUri\":\"ssl://fe582618a7.st1.iotda-device.cn-north-4.myhuaweicloud.com:8883\"}";
        clientConf = JsonUtil.convertJsonStringToObject(content, ClientConf.class);


        //创建设备
        IoTDevice device = new IoTDevice(clientConf);

        //创建设备服务
        SmokeDetectorService smokeDetectorService = new SmokeDetectorService();
        device.addService("smokeDetector", smokeDetectorService);

        if (device.init() != 0) {
            return;
        }
        System.out.println("connect ok");

        device.getClient().setCommandListener(new CommandListener() {
            @Override
            public void onCommand(String requestId, String serviceId, String commandName, Map<String, Object> paras) {
                CommandRsp commandRsp = new CommandRsp(0);
                device.getClient().respondCommand(requestId, commandRsp);
                if("setReportingFrequency".equals(commandName)) {
                    SLEEP_TIME = (int)paras.get("value") * 1000;
                }

            }
        });

        while (true) {

            //随机生成属性值
            Random rand = new Random();
            smokeDetectorService.setConcentration(rand.nextFloat() * 100.0f);
            smokeDetectorService.setTemperature(rand.nextFloat() * 100.0f);
            smokeDetectorService.setHumidity(rand.nextInt(100));
            smokeDetectorService.setSmokeAlarm(1);
            smokeDetectorService.firePropertiesChanged();
            SLEEP_TIME = Math.max(SLEEP_TIME, 1000);
            Thread.sleep(SLEEP_TIME);
        }

    }

    /**
     * 烟感服务，支持属性：报警标志、烟雾浓度、温度、湿度
     * 支持的命令：响铃报警
     */
    public static class SmokeDetectorService extends AbstractService {

        //按照设备模型定义属性，注意属性的name和类型需要和模型一致
        @Property(name = "alarm", writeable = true)
        int smokeAlarm = 0;
        @Property(name = "smokeConcentration", writeable = false)
        float concentration = 0.0f;
        @Property(writeable = false)
        int humidity;
        @Property(writeable = false)
        float temperature;
        private Logger log = Logger.getLogger(this.getClass());

        //定义命令，注意接口入参和返回值类型是固定的不能修改，否则会出现运行时错误
        @DeviceCommand(name = "ringAlarm")
        public CommandRsp alarm(Map<String, Object> paras) {
            int duration = (int) paras.get("duration");
            log.info("ringAlarm  duration = " + duration);
            return new CommandRsp(0);
        }

        //按照java bean规范自动生成setter和getter接口，sdk会自动调用这些接口
        public int getSmokeAlarm() {
            return smokeAlarm;
        }

        public void setSmokeAlarm(int smokeAlarm) {
            this.smokeAlarm = smokeAlarm;
        }

        public int getHumidity() {
            return humidity;
        }

        public void setHumidity(int humidity) {
            this.humidity = humidity;
        }

        public float getTemperature() {
            return temperature;
        }

        public void setTemperature(float temperature) {
            this.temperature = temperature;
        }

        public float getConcentration() {
            return concentration;
        }

        public void setConcentration(float concentration) {
            this.concentration = concentration;
        }

    }

}
