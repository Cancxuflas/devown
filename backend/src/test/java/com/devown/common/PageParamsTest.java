package com.devown.common;

import com.devown.common.pagination.PageParams;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PageParamsTest {

    @Test
    void usaValoresPorDefecto() {
        PageParams p = PageParams.of(null, null);
        assertThat(p.page()).isEqualTo(0);
        assertThat(p.size()).isEqualTo(PageParams.DEFAULT_SIZE);
    }

    @Test
    void limitaElTamanoMaximoYNoPermiteNegativos() {
        PageParams p = PageParams.of(-5, 10_000);
        assertThat(p.page()).isEqualTo(0);
        assertThat(p.size()).isEqualTo(PageParams.MAX_SIZE);
    }
}
