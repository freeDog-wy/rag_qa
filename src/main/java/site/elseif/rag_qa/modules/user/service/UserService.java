package site.elseif.rag_qa.modules.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import site.elseif.rag_qa.modules.user.domain.User;
import site.elseif.rag_qa.modules.user.dto.LoginDTO;
import site.elseif.rag_qa.modules.user.dto.RegisterDTO;
import site.elseif.rag_qa.modules.user.vo.LoginVO;

/**
 * 用户服务接口
 */
public interface UserService extends IService<User> {

    /**
     * 用户注册
     */
    void register(RegisterDTO registerDTO);

    /**
     * 用户登录
     */
    LoginVO login(LoginDTO loginDTO);
}
