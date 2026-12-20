package com.yesilim.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web arayüzünün (form ile giriş, oturum, CSRF) güvenlik davranışının entegrasyon testi. */
class WebSecurityIT extends ApiIntegrationTest {

    private MockHttpSession formLogin(String email) throws Exception {
        MvcResult result = mvc.perform(post("/login").with(csrf())
                        .param("email", email)
                        .param("password", PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void loginAndRegisterPagesArePublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("Giriş yap")));
        mvc.perform(get("/register")).andExpect(status().isOk()).andExpect(content().string(containsString("Hesap oluştur")));
    }

    @Test
    void registerThroughFormThenLoginAndSeeOwnName() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("displayName", "Ayşe Yılmaz")
                        .param("email", "ayse@ornek.com")
                        .param("password", PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        MockHttpSession session = formLogin("ayse@ornek.com");

        mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ayşe Yılmaz")))
                .andExpect(content().string(containsString("Henüz bitki eklemediniz")));
    }

    @Test
    void duplicateRegistrationShowsFormError() throws Exception {
        register("ayse@ornek.com", "Ayşe");

        mvc.perform(post("/register").with(csrf())
                        .param("displayName", "Başka")
                        .param("email", "ayse@ornek.com")
                        .param("password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bu e-posta adresi zaten kayıtlı")));
    }

    @Test
    void wrongPasswordRedirectsBackWithError() throws Exception {
        register("ayse@ornek.com", "Ayşe");

        mvc.perform(post("/login").with(csrf())
                        .param("email", "ayse@ornek.com")
                        .param("password", "yanlis-sifre"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void formsWithoutCsrfTokenAreRejected() throws Exception {
        mvc.perform(post("/register")
                        .param("displayName", "Ayşe")
                        .param("email", "ayse@ornek.com")
                        .param("password", PASSWORD))
                .andExpect(status().isForbidden());
        assertThat(userRepository.count()).isZero();
    }

    @Test
    void plantCreatedInWebBelongsToLoggedInUserOnly() throws Exception {
        register("ayse@ornek.com", "Ayşe");
        register("mehmet@ornek.com", "Mehmet");
        MockHttpSession ayse = formLogin("ayse@ornek.com");

        mvc.perform(post("/plants").with(csrf()).session(ayse)
                        .param("name", "Fesleğen")
                        .param("wateringIntervalDays", "2")
                        .param("lastWatered", LocalDate.now().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        mvc.perform(get("/").session(ayse)).andExpect(content().string(containsString("Fesleğen")));
        mvc.perform(get("/").session(formLogin("mehmet@ornek.com")))
                .andExpect(content().string(not(containsString("Fesleğen"))));
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        register("ayse@ornek.com", "Ayşe");
        MockHttpSession session = formLogin("ayse@ornek.com");

        mvc.perform(post("/logout").with(csrf()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));

        mvc.perform(get("/").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }
}
