package com.github.zeng.alt.workflow.model;

import com.github.zeng.alt.api.rest.PageQuery;
import com.github.zeng.alt.domain.base.BasePage;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 工作流分页查询基类
 *
 * @author zengAlt
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(name = "工作流分页查询")
public class WorkflowPageQuery extends BasePage {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 默认按创建时间倒序
     */
    public WorkflowPageQuery() {
        setSort("startTime");
        setOrder("desc");
    }

    /**
     * 历史记录和批注接口的分页参数，兼容旧调用的 pageNum。
     *
     * @param pageNo 从 1 开始的页码
     * @param pageSize 每页数量
     * @param pageNum 旧客户端使用的页码
     */
    public record LegacyQuery(@Min(1) Integer pageNo, @Min(1) Integer pageSize, @Min(1) Integer pageNum) {
        public PageQuery toPageQuery() {
            return PageQuery.withFallback(pageNo, pageSize, pageNum == null ? 1 : pageNum, 20);
        }
    }
}
