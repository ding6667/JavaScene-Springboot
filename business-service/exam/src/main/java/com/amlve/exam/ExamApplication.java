package com.amlve.exam;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
// @Async 需要显式开启，否则 @Async("examGradingExecutor") 静默退化为同步执行
@EnableAsync
@EnableFeignClients(basePackages = {
        "com.amlve.knowledgeapi.service",
        "com.amlve.agentquestionapi.service",
        "com.amlve.agentscoreapi.service",
        "com.amlve.teachapi.service",
        "com.amlve.systemapi.service",
        "com.amlve.studyapi.service"})
public class ExamApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExamApplication.class, args);
    }
}
