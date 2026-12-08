package com.anchoros;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AnchorOsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullWorkflow_mainlineInboxPromoteAndReview() throws Exception {
        // 1. 更新核心主线
        mockMvc.perform(put("/api/mainline/goal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "主线：拿下 Java 后端 Offer",
                                  "description": "每天聚焦 1-3 件小事"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("主线：拿下 Java 后端 Offer"));

        // 2. 在思维倾倒箱记一条想法
        MvcResult thoughtResult = mockMvc.perform(post("/api/inbox/thoughts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "复盘昨天面试被问到的线程池参数问题",
                                  "category": "WORK"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARKED"))
                .andReturn();

        JsonNode thoughtNode = objectMapper.readTree(thoughtResult.getResponse().getContentAsString());
        long thoughtId = thoughtNode.path("data").path("id").asLong();
        assertThat(thoughtId).isPositive();

        // 3. 将想法一键提拔为今日主线聚焦任务
        MvcResult promoteResult = mockMvc.perform(post("/api/inbox/thoughts/" + thoughtId + "/promote"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thought.status").value("PROMOTED"))
                .andExpect(jsonPath("$.data.task.status").value("TODO"))
                .andReturn();

        long taskId = objectMapper.readTree(promoteResult.getResponse().getContentAsString())
                .path("data").path("task").path("id").asLong();

        // 4. 勾选完成该主线任务
        mockMvc.perform(patch("/api/mainline/tasks/" + taskId + "/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));

        // 5. 保存今日极简复盘
        mockMvc.perform(put("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "energyLevel": 4,
                                  "progressNote": "完成了线程池复盘并投了 3 家公司",
                                  "distractionNote": "下午差点去刷了一小时技术框架对比，及时停住了"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.energyLevel").value(4));

        // 6. 验证概览统计
        mockMvc.perform(get("/api/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayDoneTasks").value(1))
                .andExpect(jsonPath("$.data.totalReviews").value(1));
    }
}
