package com.smartstock.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * L'assistant est reserve a l'administrateur : un employe ou un visiteur ne
 * doit jamais atteindre la page ni l'API de questions.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AIStockSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("L'administrateur ouvre la page de l'assistant")
    @WithMockUser(username = "admin_test", roles = "ADMIN")
    void adminAccedeALaPage() throws Exception {
        mockMvc.perform(get("/assistant"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("AI Stock Assistant")));
    }

    @Test
    @DisplayName("L'administrateur peut poser une question et recoit du JSON")
    @WithMockUser(username = "admin_test", roles = "ADMIN")
    void adminPoseUneQuestion() throws Exception {
        mockMvc.perform(post("/assistant/api/ask")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Combien de produits avons-nous ?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intention").value("NOMBRE_PRODUITS"))
                .andExpect(jsonPath("$.source").value("LOCAL"));
    }

    @Test
    @DisplayName("Une question vide est refusee en 400, jamais executee")
    @WithMockUser(username = "admin_test", roles = "ADMIN")
    void questionVideRefusee() throws Exception {
        mockMvc.perform(post("/assistant/api/ask")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreur").value("La question ne peut pas etre vide."));
    }

    @Test
    @DisplayName("Un employe est redirige vers l'acces refuse (page)")
    @WithMockUser(username = "employe_test", roles = "EMPLOYEE")
    void employeRefuseSurLaPage() throws Exception {
        mockMvc.perform(get("/assistant"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/acces-refuse"));
    }

    @Test
    @DisplayName("Un employe ne peut pas appeler l'API de l'assistant")
    @WithMockUser(username = "employe_test", roles = "EMPLOYEE")
    void employeRefuseSurLApi() throws Exception {
        mockMvc.perform(post("/assistant/api/ask")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Quels produits sont en rupture ?\"}"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/acces-refuse"));
    }

    @Test
    @DisplayName("Un visiteur non connecte est renvoye vers la page de connexion")
    void visiteurRedirigeVersLogin() throws Exception {
        mockMvc.perform(get("/assistant"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
