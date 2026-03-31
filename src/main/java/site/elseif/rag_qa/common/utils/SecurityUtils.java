package site.elseif.rag_qa.common.utils;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import site.elseif.rag_qa.common.security.SecurityUser;

/**
 * 安全工具类
 */
public class SecurityUtils {

    /**
     * 获取当前登录用户ID
     */
    @Transactional
    public static Long getCurrentUserId() {
        SecurityUser user = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return user.getUserId();
    }

    /**
     * 获取当前登录用户名
     */
    @Transactional
    public static String getCurrentUsername() {
        SecurityUser user = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return user.getUsername();
    }
}
