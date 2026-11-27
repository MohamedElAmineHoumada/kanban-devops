package com.kanban;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class KanbanApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    private long create(String url, String json) throws Exception {
        String body = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return om.readTree(body).get("id").asLong();
    }

    @Test
    void versionEndpointAnswers() throws Exception {
        mvc.perform(get("/api/version"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("test"));
    }

    @Test
    void cardMovesBetweenColumnsAndIsLogged() throws Exception {
        long board = create("/api/boards", "{\"name\":\"Sprint 1\"}");
        long todo = create("/api/boards/" + board + "/columns", "{\"name\":\"A faire\"}");
        long done = create("/api/boards/" + board + "/columns", "{\"name\":\"Termine\"}");
        long card = create("/api/columns/" + todo + "/cards", "{\"title\":\"Jenkinsfile\",\"description\":\"\"}");

        mvc.perform(put("/api/cards/" + card + "/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"columnId\":" + done + ",\"position\":0}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/boards/" + board))
                .andExpect(jsonPath("$.columns[0].cards").isEmpty())
                .andExpect(jsonPath("$.columns[1].cards[0].title").value("Jenkinsfile"));

        mvc.perform(get("/api/history"))
                .andExpect(jsonPath("$[0].action").value("MOVE"));
    }

    @Test
    void exportCsvContainsHeaderAndCard() throws Exception {
        long board = create("/api/boards", "{\"name\":\"Export\"}");
        long col = create("/api/boards/" + board + "/columns", "{\"name\":\"Col\"}");
        create("/api/columns/" + col + "/cards", "{\"title\":\"Carte CSV\",\"description\":\"d\"}");

        mvc.perform(get("/api/export?format=csv"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("board,column,card,description,position")))
                .andExpect(content().string(containsString("Carte CSV")));
    }

    @Test
    void blankNameIsRejected() throws Exception {
        mvc.perform(post("/api/boards").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
    }
}
