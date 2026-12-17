package com.github.zeng.alt.api.rest;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 Spring Data 分页和手动分页的响应格式。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class PageRestResponseTest {

    @Test
    void preservesMappedContentAndConvertsPageNumberOnce() {
        final var page = new PageImpl<>(List.of(3, 4), PageRequest.of(1, 2), 7);
        final PageRestResponse<String> response = PageRestResponse.of(page.map(Object::toString));

        assertThat(response.isSuccess()).isTrue();
        final PageEntity<String> result = response.getData();
        assertThat(result.getPageData()).containsExactly("3", "4");
        assertThat(result.getTotal()).isEqualTo(7L);
        assertThat(result.getPageSize()).isEqualTo(2);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getFirstNum()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(4L);
    }

    @Test
    void keepsRequestedPageForEmptyResults() {
        final PageEntity<String> result = PageRestResponse.of(Page.<String>empty(PageRequest.of(2, 20))).getData();

        assertThat(result.getPageData()).isEmpty();
        assertThat(result.getPageNum()).isEqualTo(3);
        assertThat(result.getPageSize()).isEqualTo(20);
        assertThat(result.getTotal()).isZero();
    }

    @Test
    void supportsEmptyUnpagedResults() {
        final PageEntity<String> result = PageRestResponse.of(Page.<String>empty()).getData();

        assertThat(result.getPageNum()).isOne();
        assertThat(result.getPageSize()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }

    @Test
    void keepsOneBasedPageNumbersForManualPagination() {
        final PageEntity<String> result = PageRestResponse.of(Set.of("item"), 21L, 10, 3).getData();

        assertThat(result.getPageData()).containsExactly("item");
        assertThat(result.getPageNum()).isEqualTo(3);
        assertThat(result.getTotal()).isEqualTo(21L);
        assertThat(result.getPageSize()).isEqualTo(10);
    }
}
