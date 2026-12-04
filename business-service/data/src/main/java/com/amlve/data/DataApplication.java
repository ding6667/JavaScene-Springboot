package com.amlve.data;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 学情数据中台启动类。
 * <p>
 * 分层约束：本服务是唯一持有 javascene_data 的业务服务；
 * 数据来源经 study-api / exam-api / knowledge-api / system-api，
 * 报告文本经 agent-analysis-api 调 Dify，自身不直连 Dify。
 */
@EnableScheduling
@SpringBootApplication
@EnableFeignClients(basePackages = {
        "com.amlve.studyapi.service",
        "com.amlve.examapi.service",
        "com.amlve.knowledgeapi.service",
        "com.amlve.systemapi.service",
        "com.amlve.agentanalysisapi.service"})
public class DataApplication {

    public static void main(String[] args) {
        SpringApplication.run(DataApplication.class, args);
    }
}
