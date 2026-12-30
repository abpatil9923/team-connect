package com.cdac.teamconnect.controller;

import com.cdac.teamconnect.dto.AuthDtos;
import com.cdac.teamconnect.service.AuthService;
import com.cdac.teamconnect.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AuthControllerValidationTests {

    @Autowired MockMvc mvc;
    @MockitoBean AuthService authService;

    @Test
    void rejectsMissingRegistrationFieldsAndDoesNotCallService() throws Exception {
        post("/api/auth/register", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.lastName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        verifyNoInteractions(authService);
    }

    @Test
    void rejectsMalformedEmailsForLoginAndForgotPassword() throws Exception {
        post("/api/auth/login", "{\"email\":\"user@localhost\",\"password\":\"password123\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        post("/api/auth/forgot-password", "{\"email\":\"bad@@example.com\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        String tooLongEmail = "a@" + "x.".repeat(125) + "comx";
        post("/api/auth/forgot-password", "{\"email\":\"" + tooLongEmail + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").value("Email must be at most 255 characters"));
        verifyNoInteractions(authService);
    }

    @Test
    void rejectsNamesWithDigitsOrSpecialCharacters() throws Exception {
        post("/api/auth/register", "{\"firstName\":\"Al3x\",\"lastName\":\"Doe\",\"email\":\"alex@example.com\",\"password\":\"password123\",\"policyChecked\":true}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.firstName").value("First name must contain letters only"));
        post("/api/auth/register", "{\"firstName\":\"Alex\",\"lastName\":\"Doe!\",\"email\":\"alex@example.com\",\"password\":\"password123\",\"policyChecked\":true}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.lastName").value("Last name must contain letters only"));
        post("/api/auth/register", "{\"firstName\":\"" + "A".repeat(101) + "\",\"lastName\":\"Doe\",\"email\":\"alex@example.com\",\"password\":\"password123\",\"policyChecked\":true}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.firstName").value("First name must be at most 100 characters"));
        verifyNoInteractions(authService);
    }

    @Test
    void rejectsInvalidPasswordLengthsAndUnacceptedPolicy() throws Exception {
        post("/api/auth/register", "{\"firstName\":\"Alex\",\"lastName\":\"Doe\",\"email\":\"alex@example.com\",\"password\":\"short\",\"policyChecked\":false}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.policyChecked").value("You must accept the terms and privacy policy"));
        post("/api/auth/reset-password", "{\"token\":\"valid-token\",\"newPassword\":\"tiny\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.newPassword").exists());
        verifyNoInteractions(authService);
    }

    @Test
    void rejectsMissingResetToken() throws Exception {
        post("/api/auth/reset-password", "{\"token\":\" \",\"newPassword\":\"password123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").value("Reset token is required"));
        verifyNoInteractions(authService);
    }

    @Test
    void validRequestsReachService() throws Exception {
        when(authService.register(any())).thenReturn(new AuthDtos.AuthResponse("access", "Bearer", 900));
        when(authService.login(any())).thenReturn(new AuthDtos.AuthResponse("access", "Bearer", 900));

        post("/api/auth/register", "{\"firstName\":\"Alex\",\"lastName\":\"Doe\",\"email\":\"alex@example.com\",\"password\":\"password123\",\"policyChecked\":true}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.accessToken").value("access"));
        post("/api/auth/login", "{\"email\":\"alex@example.com\",\"password\":\"password123\"}")
                .andExpect(status().isOk());
        post("/api/auth/forgot-password", "{\"email\":\"alex@example.com\"}")
                .andExpect(status().isOk());
        post("/api/auth/reset-password", "{\"token\":\"valid-token\",\"newPassword\":\"password456\"}")
                .andExpect(status().isOk());

        verify(authService).register(any());
        verify(authService).login(any());
        verify(authService).forgotPassword(any());
        verify(authService).resetPassword(any());
    }

    private org.springframework.test.web.servlet.ResultActions post(String path, String body) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
