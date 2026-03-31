package site.elseif.rag_qa.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import site.elseif.rag_qa.common.security.SecurityUser;
import site.elseif.rag_qa.common.utils.JwtUtils;
import site.elseif.rag_qa.modules.user.domain.User;
import site.elseif.rag_qa.modules.user.dto.LoginDTO;
import site.elseif.rag_qa.modules.user.dto.RegisterDTO;
import site.elseif.rag_qa.modules.user.mapper.UserMapper;
import site.elseif.rag_qa.modules.user.service.UserService;
import site.elseif.rag_qa.modules.user.vo.LoginVO;
import cn.hutool.core.util.ObjectUtil;

/**
 * 用户服务实现类
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;

    public UserServiceImpl(PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager, JwtUtils jwtUtils) {
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
    }

    @Override
    @Transactional
    public void register(RegisterDTO registerDTO) {
        // 校验两次密码是否一致
        if (!registerDTO.getPassword().equals(registerDTO.getConfirmPassword())) {
            throw new RuntimeException("两次密码输入不一致");
        }
        // 校验用户名是否已存在
        Long count = baseMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, registerDTO.getUsername()));
        if (count > 0) {
            throw new RuntimeException("用户名已存在");
        }
        // 注册用户
        User user = new User();
        user.setUsername(registerDTO.getUsername());
        user.setPassword(passwordEncoder.encode(registerDTO.getPassword()));
        user.setNickname(ObjectUtil.defaultIfBlank(registerDTO.getNickname(), registerDTO.getUsername()));
        user.setEmail(registerDTO.getEmail());
        user.setStatus(1);
        baseMapper.insert(user);
    }

    @Override
    @Transactional
    public LoginVO login(LoginDTO loginDTO) {
        // 认证
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginDTO.getUsername(), loginDTO.getPassword())
        );
        System.out.println("authentied");
        // 获取用户信息
        SecurityUser securityUser = (SecurityUser) authentication.getPrincipal();
        User user = baseMapper.selectById(securityUser.getUserId());
        if (user.getStatus() != 1) {
            throw new RuntimeException("用户已被禁用");
        }
        // 生成token
        String token = jwtUtils.generateToken(user.getId(), user.getUsername());
        // 封装返回
        LoginVO loginVO = new LoginVO();
        loginVO.setUserId(user.getId());
        loginVO.setUsername(user.getUsername());
        loginVO.setNickname(user.getNickname());
        loginVO.setAvatar(user.getAvatar());
        loginVO.setToken(token);
        return loginVO;
    }
}
