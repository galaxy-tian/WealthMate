package com.factor.interfaces.rest;

import com.factor.application.auth.AuthApplicationService;
import com.factor.common.api.ApiResponse;
import com.factor.interfaces.rest.dto.LoginRequest;
import com.factor.interfaces.rest.vo.LoginVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthApplicationService authApplicationService;

    public AuthController(AuthApplicationService authApplicationService) {
        this.authApplicationService = authApplicationService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginVO> login(@Valid @RequestBody LoginRequest request, jakarta.servlet.http.HttpServletRequest http) {
        var result=LoginVO.from(authApplicationService.login(request.username(), request.password(), request.userType()));
        if (http.getSession(false)!=null) http.getSession(false).invalidate();
        http.getSession().setAttribute("actorId",result.account().id());
        return ApiResponse.ok(result);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(jakarta.servlet.http.HttpServletRequest http) {
        if(http.getSession(false)!=null) http.getSession(false).invalidate();
        return ApiResponse.ok("ok",null);
    }
}
