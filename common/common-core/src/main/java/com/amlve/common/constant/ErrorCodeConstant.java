package com.amlve.common.constant;

public class ErrorCodeConstant {

    public static final int UNAUTHORIZED = 401;
    /** HTTP 400：参数校验失败 */
    public static final int BAD_REQUEST = 400;
    /** HTTP 404：接口/资源不存在 */
    public static final int NOT_FOUND_HTTP = 404;
    /** HTTP 429：请求限流 */
    public static final int TOO_MANY_REQUESTS = 429;
    /** HTTP 503：服务繁忙/熔断降级 */
    public static final int SERVICE_UNAVAILABLE = 503;
    // ===== 通用错误码（1000-1999） =====

    /**
     * 系统内部错误（未捕获的异常）
     * 例如：空指针异常、数据库连接失败等
     */
    public static final int SYSTEM_ERROR = 1000;

    /**
     * 业务操作成功（和 HTTP 200 不同，这是业务层面的成功）
     * 注意：业务成功时也应该返回 HTTP 200
     */
    public static final int SUCCESS = 200;

    /**
     * 请求参数无效
     * 例如：邮箱格式错误、手机号位数不对、JSON 解析失败
     */
    public static final int PARAM_INVALID = 1001;

    /**
     * 缺少必要的请求参数
     * 例如：@RequestParam 标注的参数未传入
     */
    public static final int PARAM_MISSING = 1002;

    /**
     * 请求的资源不存在（业务层面）
     * 例如：用户 ID 对应的用户不存在、任务 ID 对应的任务已删除
     * 注意：这和 HTTP 404 不同，HTTP 404 是接口不存在
     */
    public static final int NOT_FOUND = 1003;

    /**
     * HTTP 方法不允许
     * 例如：用 POST 请求一个只支持 GET 的接口
     */
    public static final int METHOD_NOT_ALLOWED = 1004;

    /**
     * 不支持的 MediaType（请求头 Content-Type 错误）
     * 例如：接口要求 application/json，但传了 multipart/form-data
     */
    public static final int UNSUPPORTED_MEDIA_TYPE = 1005;

    /**
     * token 过期
     */
    public static final int TOKEN_EXPIRED = 1006;




    /**
     * 上传的文件大小超过限制
     * 配合 spring.servlet.multipart.max-file-size 配置使用
     */
    public static final int FILE_SIZE_EXCEEDED = 2002;

    /**
     * 文件不存在（业务层面）
     * 例如：根据 storage_path 查找文件时发现磁盘文件已被删除
     * 注意：和 NOT_FOUND（1003）的区别在于，这个专门针对文件
     */
    public static final int FILE_NOT_FOUND = 2003;


    // ===== 业务错误码（3000-3999） =====

    /**
     * 通用业务错误（兜底）
     * 当没有更具体的业务错误码时使用
     * 例如：订单状态不允许取消、余额不足
     */
    public static final int BUSINESS_ERROR = 3000;

    //未知错误
    public static final int UNKNOWN_ERROR = 3001;

    /**
     * PPT 预览不可用（无 IR / renderVersion=0 / 历史记录未补生成）
     * 前端据此隐藏预览入口，不弹错误
     */
    public static final int PPT_PREVIEW_UNSUPPORTED = 3002;

    /**
     * PPT 预览 DrawOp 构建失败（IR 存在但本次构建异常）
     * 前端弹层内提示重试，保留下载
     */
    public static final int PPT_PREVIEW_BUILD_FAILED = 3003;

    /** 主题令牌/示例数据校验失败（字段级 errors 随消息返回） */
    public static final int PPT_THEME_TOKEN_INVALID = 3004;

    /** 背景图类型/体积/像素非法 */
    public static final int PPT_THEME_BG_IMAGE_INVALID = 3005;

    /** 主题背景图资产不存在或已清理 */
    public static final int PPT_THEME_ASSET_NOT_FOUND = 3006;

    /** 系统主题只读 / 非本人主题，不可编辑 */
    public static final int PPT_THEME_NOT_EDITABLE = 3007;

    /** 主题版本冲突（多标签页并发保存） */
    public static final int PPT_THEME_VERSION_CONFLICT = 3008;

    /** 主题预览渲染失败 */
    public static final int PPT_THEME_PREVIEW_FAILED = 3009;
    public static final int ACCESS_DENIED = 403;
    public static final int ERROR = 500;
}
