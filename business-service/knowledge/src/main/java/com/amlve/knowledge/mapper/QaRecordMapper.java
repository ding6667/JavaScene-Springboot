package com.amlve.knowledge.mapper;

import com.amlve.knowledge.tableEnt.QaRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 问答记录 Mapper（原 agent-qa 的 QaRecordMapper 迁入）。
 */
@Mapper
public interface QaRecordMapper extends BaseMapper<QaRecord> {

    /**
     * 会话在库里的最大轮次，供 agent-qa 校正 Redis 计数。
     */
    @Select("SELECT MAX(round_no) FROM qa_record WHERE session_id = #{sessionId} AND deleted = 0")
    Integer selectMaxRoundNo(@Param("sessionId") String sessionId);
}
