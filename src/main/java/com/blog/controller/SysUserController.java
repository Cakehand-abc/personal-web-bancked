package com.blog.controller;

import com.blog.common.Result;
import com.blog.entity.SysUser;
import com.blog.service.SysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
public class SysUserController {

    @Autowired
    private SysUserService sysUserService;

    /**
     * [管理端] 获取管理员列表（脱敏，不返回密码）
     */
    @GetMapping("/admin/list")
    public Result<List<SysUser>> listAdmins() {
        List<SysUser> users = sysUserService.list().stream().peek(u -> u.setPassword(null)).collect(Collectors.toList());
        return Result.success(users);
    }

    /**
     * [管理端] 创建新的管理员账号 (如面试官专用账号)
     */
    @PostMapping("/admin/create")
    public Result<String> createAdmin(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String password = body.get("password");
        if (username == null || password == null) {
            return Result.error(400, "账号和密码不能为空");
        }
        try {
            sysUserService.createAdmin(username, password);
            return Result.success("创建管理员账号成功");
        } catch (Exception e) {
            return Result.error(500, e.getMessage());
        }
    }

    /**
     * [管理端] 删除某个管理员账号（禁止自删与删除最后一个管理员）
     */
    @DeleteMapping("/admin/{id}")
    public Result<String> deleteAdmin(@PathVariable Long id) {
        SysUser target = sysUserService.getById(id);
        if (target == null) {
            return Result.error(404, "管理员账号不存在");
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null && auth.getName().equals(target.getUsername())) {
            return Result.error(400, "不能删除当前登录的管理员账号");
        }
        if (sysUserService.count() <= 1) {
            return Result.error(400, "系统中至少需要保留一名管理员");
        }
        sysUserService.removeById(id);
        return Result.success("删除管理员成功");
    }
}
