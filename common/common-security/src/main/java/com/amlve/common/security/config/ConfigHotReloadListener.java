package com.amlve.common.security.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.ApplicationListener;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.EnvironmentCapable;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Nacos 配置热更新：把 {@code @ConfigurationProperties} Bean 从最新的 Environment 重新绑定。
 * <p>
 * 背景：Spring Cloud Alibaba 2023 的 config-data 模式在 Nacos 变更时会重载配置并触发
 * {@code ContextRefresher.refresh()}，但其计算出的变更键集为空，导致 Spring 的
 * {@code ConfigurationPropertiesRebinder} 跳过重绑定——只有 {@code @RefreshScope} Bean 会被重建。
 * 本监听器挂在 {@link EnvironmentChangeEvent}（由 refresh() 在环境更新之后发布）上，
 * 对全部配置属性 Bean 做一次显式 rebind，并补发带键集的环境变更事件
 * （顺带触达 LoggingRebinder，使 logging.level.* 也能热生效）。
 * <p>
 * 安全过滤链等一次性装配的 Bean 不在热更新范围内（改 exclude-paths 仍需重启）。
 */
@Slf4j
public class ConfigHotReloadListener implements ApplicationListener<EnvironmentChangeEvent>,
        ApplicationContextAware, EnvironmentCapable {

    private ApplicationContext context;

    private ConfigurableEnvironment environment;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.context = applicationContext;
        if (applicationContext.getEnvironment() instanceof ConfigurableEnvironment env) {
            this.environment = env;
        }
    }

    @Override
    public Environment getEnvironment() {
        return environment;
    }

    /** 防重入：本监听器自己补发的环境变更事件会再次进入，避免无限循环 */
    private final ThreadLocal<Boolean> rebinding = ThreadLocal.withInitial(() -> false);

    @Override
    public void onApplicationEvent(EnvironmentChangeEvent event) {
        if (context == null || environment == null || rebinding.get()) {
            return;
        }
        rebinding.set(true);
        try {
            doRebind();
        } finally {
            rebinding.set(false);
        }
    }

    private void doRebind() {
        Set<String> changedPrefixes = new LinkedHashSet<>();
        Map<String, Object> beans = context.getBeansWithAnnotation(ConfigurationProperties.class);
        for (Map.Entry<String, Object> entry : beans.entrySet()) {
            Object bean = entry.getValue();
            // @RefreshScope 代理由 ContextRefresher.refreshAll() 重建，这里跳过
            if (AopUtils.isAopProxy(bean)) {
                continue;
            }
            ConfigurationProperties annotation = AnnotationUtils.findAnnotation(
                    bean.getClass(), ConfigurationProperties.class);
            if (annotation == null) {
                continue;
            }
            String prefix = StringUtils.hasText(annotation.prefix())
                    ? annotation.prefix() : annotation.value();
            if (!StringUtils.hasText(prefix)) {
                continue;
            }
            try {
                Binder.get(environment).bind(prefix, Bindable.ofInstance(bean));
                changedPrefixes.add(prefix);
                log.debug("配置热更新：已重绑定 {}（prefix={}）", entry.getKey(), prefix);
            } catch (Exception e) {
                log.warn("配置热更新失败: bean={}, prefix={}, cause={}", entry.getKey(), prefix, e.getMessage());
            }
        }
        if (!changedPrefixes.isEmpty()) {
            // 补发环境变更事件：LoggingRebinder 据此重设 logging.level.*；配置属性重绑已是幂等操作
            context.publishEvent(new EnvironmentChangeEvent(context, changedPrefixes));
        }
        log.info("Nacos 配置刷新完成：重绑定 {} 个配置属性 Bean {}", changedPrefixes.size(), changedPrefixes);
    }
}
