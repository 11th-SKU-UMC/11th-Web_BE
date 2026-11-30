package com.umc.movie.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc.movie.dto.MemberUpdateRequest;
import com.umc.movie.dto.SignUpRequest;
import com.umc.movie.entity.Member;
import com.umc.movie.repository.MemberRepository;
import com.umc.movie.util.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberApiTest {

    private static final String ENCODED_PASSWORD = "$2a$10$abcdefghijklmnopqrstuv";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @ParameterizedTest(name = "닉네임이 \"{0}\"이면 400과 COMMON4001을 응답하고 가입되지 않는다")
    @ValueSource(strings = {"..", "영화/조아", "영화 조아", "movie.lover"})
    void signUpWithInvalidNickname(String nickname) throws Exception {
        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SignUpRequest("challenger@umc.com", "Umc1234!", nickname))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(memberRepository.count()).isZero();
    }

    @Test
    @DisplayName("이메일이 254자를 넘으면 400과 COMMON4001을 응답하고 가입되지 않는다")
    void signUpWithTooLongEmail() throws Exception {
        String email = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(58) + ".com";

        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SignUpRequest(email, "Umc1234!", "영화조아"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"))
                .andExpect(jsonPath("$.message").value("이메일은 254자 이하로 입력해주세요."));

        assertThat(memberRepository.count()).isZero();
    }

    @Test
    @DisplayName("다른 회원이 쓰는 닉네임으로 내 정보를 수정하면 409와 MEMBER4092를 응답한다")
    void updateMyInfoWithDuplicatedNickname() throws Exception {
        memberRepository.save(Member.builder()
                .email("other@umc.com")
                .password(ENCODED_PASSWORD)
                .nickname("영화조아")
                .build());
        Member me = memberRepository.save(Member.builder()
                .email("me@umc.com")
                .password(ENCODED_PASSWORD)
                .nickname("나는누구")
                .build());
        String authorizationHeader = "Bearer " + jwtUtil.createAccessToken(me.getMemberId(), me.getEmail());

        mockMvc.perform(patch("/members/me")
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MemberUpdateRequest("영화조아"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER4092"));
    }

    @ParameterizedTest(name = "닉네임이 {0}자면 201로 가입된다")
    @ValueSource(ints = {2, 12})
    void signUpWithBoundaryNicknameLength(int length) throws Exception {
        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SignUpRequest("challenger@umc.com", "Umc1234!", "가".repeat(length)))))
                .andExpect(status().isCreated());

        assertThat(memberRepository.count()).isEqualTo(1);
    }

    @ParameterizedTest(name = "닉네임이 {0}자면 400과 COMMON4001을 응답하고 가입되지 않는다")
    @ValueSource(ints = {1, 13})
    void signUpWithOutOfRangeNicknameLength(int length) throws Exception {
        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SignUpRequest("challenger@umc.com", "Umc1234!", "가".repeat(length)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(memberRepository.count()).isZero();
    }

    @Test
    @DisplayName("이메일이 정확히 254자면 201로 가입된다")
    void signUpWithMaxLengthEmail() throws Exception {
        String email = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(57) + ".com";

        mockMvc.perform(post("/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SignUpRequest(email, "Umc1234!", "영화조아"))))
                .andExpect(status().isCreated());

        assertThat(memberRepository.count()).isEqualTo(1);
    }
}