package com.omniguard.ai.riskdetector.service.huawei;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class IotServiceTest {
    @Autowired
    IotService iotService;

    @Test
    public void iotService() throws InterruptedException {
        iotService.init();
    }
}
