# XSS 输入策略

本模块按应用的 Web 栈自动适配 Spring MVC 或 WebFlux，默认启用 `security.xss.enabled=true`。两种模式共用注解、字段规则和清洗白名单。

MVC 适配位于 `xss.web`，WebFlux 适配位于 `xss.reactive`，两者使用 `xss` 中的公共策略。

组件处理控制器的 JSON 和文本请求体、函数式路由的 JSON 请求体，以及查询和路径参数。MVC 校验 Servlet 表单文本，WebFlux 校验 URL 编码的表单与绑定后的字符串请求分件。文件内容由上传接口按业务格式处理。JSON 请求先按 Jackson token 校验字符串字段，清洗后的 token 直接交给 Jackson 绑定。MVC 只解析一次原始 JSON，WebFlux 复用框架的 token 缓冲并沿用 codec 的内存限制。`Flux` 请求逐项处理 JSON 和 NDJSON。

| 策略 | 行为 |
| --- | --- |
| `PLAIN_TEXT` | 默认策略。允许普通文本、数字、布尔值和 JSON 容器。字符串中解析到 HTML 标签时返回 HTTP 400，响应中的 `field` 指明字段。 |
| `RICH_TEXT` | 用 OWASP Java HTML Sanitizer 清洗。白名单包含基本段落、列表、强调格式和 HTTPS 链接。 |
| `STRUCTURED` | 保留协议内容，由业务入口按自身格式处理。适用于 BPMN、表单定义、安全凭据等字段。 |

```java
public record NoticeCmd(
    @NotBlank String title,
    @NotBlank @XssPolicy(XssMode.RICH_TEXT) String content
) {
}
```

Controller 方法或类型可以用 `@XssPolicy(value = XssMode.RICH_TEXT, fields = "items.description")` 指定请求体路径。数组中的每项沿用数组属性路径。DTO 类型也可指定相对路径。字段和请求体参数上的声明优先，再匹配方法、类型和默认策略。

动态表单由服务端的表单定义指定富文本字段。读取历史富文本时可调用 `XssTemplate.sanitizeHtml` 使用同一白名单。前端的普通字段使用文本绑定，链接和富文本分别由对应的渲染组件处理。

`XssHtmlPolicyConfiguration` 注册默认的 `xssHtmlPolicyFactory`。宿主声明 `PolicyFactory` Bean 时，两套 Web 适配和 `XssTemplate` 共同使用宿主的策略。
