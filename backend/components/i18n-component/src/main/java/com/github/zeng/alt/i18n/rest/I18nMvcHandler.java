package com.github.zeng.alt.i18n.rest;

import com.github.zeng.alt.api.rest.RestResponse;
import com.github.zeng.alt.i18n.core.I18nMessageService;
import com.github.zeng.alt.i18n.entity.SystemI18nMessageDO;
import com.github.zeng.alt.log.BusinessType;
import com.github.zeng.alt.log.Log;
import jakarta.servlet.ServletException;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.io.IOException;
import java.util.List;

/**
 * 国际化消息 MVC Handler — 处理函数式路由的具体业务逻辑
 *
 * @author zengJiaJun
 * @since 2026年05月29日
 * @version 1.0
 */
public class I18nMvcHandler {

    private final I18nMessageService i18nMessageService;

    public I18nMvcHandler(I18nMessageService i18nMessageService) {
        this.i18nMessageService = i18nMessageService;
    }

    public ServerResponse findAll(ServerRequest request) {
        List<SystemI18nMessageDO> list = i18nMessageService.findAll();
        return ServerResponse.ok().body(RestResponse.success(list));
    }

    public ServerResponse findByCodeAndLocale(ServerRequest request) {
        String code = request.pathVariable("code");
        String locale = request.pathVariable("locale");
        return i18nMessageService.findByCodeAndLocale(code, locale)
                .map(msg -> ServerResponse.ok().body(RestResponse.success(msg)))
                .getOrElse(ServerResponse.notFound().build());
    }

    public ServerResponse findByCode(ServerRequest request) {
        String code = request.pathVariable("code");
        List<SystemI18nMessageDO> list = i18nMessageService.findByCode(code);
        return ServerResponse.ok().body(RestResponse.success(list));
    }

    public ServerResponse findByLocale(ServerRequest request) {
        String locale = request.pathVariable("locale");
        List<SystemI18nMessageDO> list = i18nMessageService.findByLocale(locale);
        return ServerResponse.ok().body(RestResponse.success(list));
    }

    @Log(
        title = "新增国际化消息",
        businessType = BusinessType.INSERT,
        isSaveRequestData = false,
        isSaveResponseData = false
    )
    public ServerResponse create(ServerRequest request) throws IOException, ServletException {
        SystemI18nMessageDO message = request.body(SystemI18nMessageDO.class);
        if (message.getId() != null) {
            return ServerResponse.badRequest().body(RestResponse.fail("新增时不能携带 ID"));
        }
        SystemI18nMessageDO saved = i18nMessageService.save(message);
        return ServerResponse.ok().body(RestResponse.success(saved));
    }

    @Log(
        title = "修改国际化消息",
        businessType = BusinessType.UPDATE,
        isSaveRequestData = false,
        isSaveResponseData = false
    )
    public ServerResponse update(ServerRequest request) throws IOException, ServletException {
        SystemI18nMessageDO message = request.body(SystemI18nMessageDO.class);
        return i18nMessageService.findByCodeAndLocale(message.getCode(), message.getLocale())
                .map(existing -> {
                    existing.setMessage(message.getMessage());
                    existing.setModule(message.getModule());
                    SystemI18nMessageDO saved = i18nMessageService.save(existing);
                    return ServerResponse.ok().body(RestResponse.success(saved));
                })
                .getOrElse(ServerResponse.notFound().build());
    }

    @Log(
        title = "按 ID 删除国际化消息",
        businessType = BusinessType.DELETE,
        isSaveRequestData = false,
        isSaveResponseData = false
    )
    public ServerResponse deleteById(ServerRequest request) {
        Long id = Long.parseLong(request.pathVariable("id"));
        i18nMessageService.deleteById(id);
        return ServerResponse.ok().body(RestResponse.success());
    }

    @Log(
        title = "按编码和语言删除国际化消息",
        businessType = BusinessType.DELETE,
        isSaveRequestData = false,
        isSaveResponseData = false
    )
    public ServerResponse deleteByCodeAndLocale(ServerRequest request) {
        String code = request.pathVariable("code");
        String locale = request.pathVariable("locale");
        i18nMessageService.deleteByCodeAndLocale(code, locale);
        return ServerResponse.ok().body(RestResponse.success());
    }
}
