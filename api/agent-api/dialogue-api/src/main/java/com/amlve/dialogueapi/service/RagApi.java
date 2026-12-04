package com.amlve.dialogueapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.dialogueapi.dto.api.StudentRagInsertDTO;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 学生作答/批改内容写入 RAG 的内部契约。
 */
@FeignClient(name = "dialogue-service", contextId = "ragApi",
        path = "/internal/dialogue/rag", configuration = FeignConfig.class)
public interface RagApi {

    @PostMapping("/addContent")
    Result<Void> addContent(@Valid @RequestBody List<StudentRagInsertDTO> ragInsertDTOs);
}
