package site.elseif.rag_qa.modules.user.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import site.elseif.rag_qa.common.domain.R;
import site.elseif.rag_qa.modules.user.dto.LoginDTO;
import site.elseif.rag_qa.modules.user.dto.RegisterDTO;
import site.elseif.rag_qa.modules.user.service.UserService;
import site.elseif.rag_qa.modules.user.vo.LoginVO;

/**
 * 用户控制器
 */
@RestController
@RequestMapping("/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 用户注册
     */
    @PostMapping("/register")
    public R<Void> register(@Valid @RequestBody RegisterDTO registerDTO) {
        userService.register(registerDTO);
        return R.ok();
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    public R<LoginVO> login(@Valid @RequestBody LoginDTO loginDTO) {
        // System.out.println("login: " + loginDTO.getUsername());
        LoginVO loginVO = userService.login(loginDTO);
        return R.ok(loginVO);
    }
}
