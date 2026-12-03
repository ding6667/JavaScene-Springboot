package com.amlve.teach.service.impl;

import com.amlve.teach.mapper.TeachPptMapper;
import com.amlve.teach.mapper.TeachPrepareRecordMapper;
import com.amlve.teach.ppt.RenderResult;
import com.amlve.teach.tableEnt.TeachPpt;
import com.amlve.teach.tableEnt.TeachPrepareRecord;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Paths;

/**
 * 补生成事务 2：先 insert teach_ppt 再回填 pptx_url，同一事务提交。
 * 独立 Bean 保证 @Transactional 生效（避免自调用失效）。
 * DB 失败时由调用方删除本次新文件（best-effort），保留原 pptx_url。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PptTxService {

    private final TeachPptMapper teachPptMapper;

    private final TeachPrepareRecordMapper teachPrepareRecordMapper;

    @Transactional(rollbackFor = Exception.class)
    public void savePptAndUrl(Long recordId, RenderResult render) {
        TeachPpt ppt = new TeachPpt();
        ppt.setRecordId(recordId);
        ppt.setFileName(Paths.get(render.filePath()).getFileName().toString());
        ppt.setFilePath(render.filePath());
        ppt.setDownloadCount(0);
        teachPptMapper.insert(ppt);

        TeachPrepareRecord patch = new TeachPrepareRecord();
        patch.setPptxUrl(render.filePath());
        teachPrepareRecordMapper.update(patch, new LambdaUpdateWrapper<TeachPrepareRecord>()
                .eq(TeachPrepareRecord::getId, recordId));
    }
}
