package com.github.zeng.alt.oss.jdbc.controller;

import com.github.zeng.alt.oss.jdbc.dao.OssFileDao;
import com.github.zeng.alt.oss.jdbc.dao.OssFileRecord;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

/**
 * 校验 JDBC 文件记录接口的 HTTP 状态、业务码和响应数据。
 *
 * @author zeng-alt
 * @since 0.0.1-SNAPSHOT
 */
class JdbcOssFileControllerTest {
    private final OssFileDao files = mock(OssFileDao.class);
    private final MockMvc mvc = standaloneSetup(new JdbcOssFileController(files)).build();

    @Test
    void returnsFileDataAndAcknowledgesDeletion() throws Exception {
        final var record = new OssFileRecord();
        record.setFileId(7L);
        when(files.findById(7L)).thenReturn(Optional.of(record));
        mvc.perform(get("/oss-files/7"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.fileId").value(7));
        mvc.perform(put("/oss-files/7").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.fileId").value(7));
        mvc.perform(delete("/oss-files/7"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(files).deleteById(7L);
    }

    @Test
    void returnsTheSameFailureForMissingFiles() throws Exception {
        mvc.perform(get("/oss-files/8"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(404));
        mvc.perform(put("/oss-files/8").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(404));
        mvc.perform(delete("/oss-files/8"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.title").value("文件记录不存在"));
    }
}
