package com.blog;

import com.blog.common.Result;
import com.blog.controller.SysUserController;
import com.blog.entity.SysUser;
import com.blog.security.OAuth2AuthenticationSuccessHandler;
import com.blog.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class OAuth2AllowlistAndUserGuardTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void oauth2AllowlistAllowsConfiguredUserCaseInsensitivelyAndRejectsOthers() {
        OAuth2AuthenticationSuccessHandler handler = new OAuth2AuthenticationSuccessHandler();
        ReflectionTestUtils.setField(handler, "allowedGithubLogins", "Cakehand-abc, trusted-peer");

        assertTrue(handler.isAllowedGithubLogin("Cakehand-abc"));
        assertTrue(handler.isAllowedGithubLogin("cakehand-abc"));
        assertTrue(handler.isAllowedGithubLogin("trusted-peer"));
        assertFalse(handler.isAllowedGithubLogin("random-stranger"));
        assertFalse(handler.isAllowedGithubLogin(""));
        assertFalse(handler.isAllowedGithubLogin(null));
    }

    @Test
    void deleteAdminBlocksSelfDeletionAndLastAdminDeletion() {
        Map<Long, SysUser> users = new HashMap<>();
        SysUser self = new SysUser();
        self.setId(1L);
        self.setUsername("admin");
        users.put(1L, self);

        SysUser other = new SysUser();
        other.setId(2L);
        other.setUsername("other_admin");
        users.put(2L, other);

        final boolean[] simulateSingleAdmin = {false};

        SysUserService stubService = (SysUserService) Proxy.newProxyInstance(
                SysUserService.class.getClassLoader(),
                new Class[]{SysUserService.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getById":
                            return users.get(args[0]);
                        case "count":
                            return simulateSingleAdmin[0] ? 1L : (long) users.size();
                        case "removeById":
                            return users.remove(args[0]) != null;
                        default:
                            return null;
                    }
                }
        );

        SysUserController controller = new SysUserController();
        ReflectionTestUtils.setField(controller, "sysUserService", stubService);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, Collections.emptyList())
        );

        // 1. Self deletion must be blocked
        Result<String> selfDeleteRes = controller.deleteAdmin(1L);
        assertEquals(400, selfDeleteRes.getCode());
        assertNotNull(users.get(1L));

        // 2. Last-admin deletion must be blocked
        simulateSingleAdmin[0] = true;
        Result<String> lastAdminRes = controller.deleteAdmin(2L);
        assertEquals(400, lastAdminRes.getCode());
        assertNotNull(users.get(2L));

        // 3. Normal deletion when > 1 admins and not self succeeds
        simulateSingleAdmin[0] = false;
        Result<String> okRes = controller.deleteAdmin(2L);
        assertEquals(200, okRes.getCode());
        assertNull(users.get(2L));
    }
}
