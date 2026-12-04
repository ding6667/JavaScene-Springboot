package com.amlve.knowledge.tableEnt;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学生问答记录（qa_record 表）。
 * <p>
 * 分层整改后由 knowledge 持有：agent-qa 只做 Dify 编排与 SSE 边缘，
 * 同步答疑与流式收尾都通过 knowledge 的本表落库。
 * <p>
 * 与库表结构强相关的两点保持不变：
 * <ul>
 *     <li>不继承 BaseEntity：qa_record 没有 update_time 列；</li>
 *     <li>is_textbook_match / tokens_used / response_time 标 ALWAYS，判不了或取不到时显式写 NULL。</li>
 * </ul>
 */
@Data
@TableName("qa_record")
public class QaRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("chapter_id")
    private Long chapterId;

    @TableField("session_id")
    private String sessionId;

    @TableField("round_no")
    private Integer roundNo;

    private String question;

    private String answer;

    @TableField("knowledge_points")
    private String knowledgePoints;

    @TableField("reference_text")
    private String referenceText;

    @TableField(value = "is_textbook_match", insertStrategy = FieldStrategy.ALWAYS)
    private Integer isTextbookMatch;

    @TableField("dify_message_id")
    private String difyMessageId;

    @TableField(value = "tokens_used", insertStrategy = FieldStrategy.ALWAYS)
    private Integer tokensUsed;

    @TableField(value = "response_time", insertStrategy = FieldStrategy.ALWAYS)
    private Integer responseTime;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
