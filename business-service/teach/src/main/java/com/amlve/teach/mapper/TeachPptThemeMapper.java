package com.amlve.teach.mapper;

import com.amlve.teach.tableEnt.TeachPptTheme;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

public interface TeachPptThemeMapper extends BaseMapper<TeachPptTheme> {

    /** 孤儿清理：所有仍被主题引用的背景图文件名（含逻辑删除过滤） */
    @org.apache.ibatis.annotations.Select(
            "SELECT bg_image FROM teach_ppt_theme WHERE deleted = 0 AND bg_image IS NOT NULL AND bg_image <> ''")
    java.util.List<String> selectReferencedBgImages();
}
