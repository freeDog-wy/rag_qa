package site.elseif.rag_qa.modules.user.vo;

import lombok.Data;

/**
 * 登录返回VO
 */
@Data
public class LoginVO {

    private Long userId;

    private String username;

    private String nickname;

    private String avatar;

    private String token;
}
