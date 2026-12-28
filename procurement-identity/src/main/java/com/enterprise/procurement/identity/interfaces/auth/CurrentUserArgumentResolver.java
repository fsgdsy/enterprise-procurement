package com.enterprise.procurement.identity.interfaces.auth;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** 把拦截器写入 request 的当前用户注入到 Controller 的 CurrentUser 参数。 */
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    /** 只处理 CurrentUser 类型的 Controller 参数。 */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CurrentUser.class.equals(parameter.getParameterType());
    }

    /** 从 request 属性中取出当前用户，缺失时按未登录处理。 */
    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        CurrentUser currentUser = (CurrentUser) webRequest.getAttribute(
            AuthenticationInterceptor.CURRENT_USER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (currentUser == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "未登录或登录已失效");
        }
        return currentUser;
    }
}
