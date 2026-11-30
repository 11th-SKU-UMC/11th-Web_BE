package com.umc.movie.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc.movie.dto.CreateMovieRecordRequest;
import com.umc.movie.entity.Favorite;
import com.umc.movie.entity.Member;
import com.umc.movie.repository.FavoriteRepository;
import com.umc.movie.repository.MemberRepository;
import com.umc.movie.repository.RatingRepository;
import com.umc.movie.util.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.sql.SQLException;

@SpringBootTest
@AutoConfigureMockMvc
class MovieRecordIntegrityApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RatingRepository ratingRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private FavoriteRepository favoriteRepository;

    private String authorizationHeader;

    @BeforeEach
    void setUp() {
        Member member = memberRepository.save(Member.builder()
                .email("challenger@umc.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .nickname("영화조아")
                .build());

        authorizationHeader = "Bearer " + jwtUtil.createAccessToken(member.getMemberId(), member.getEmail());
    }

    @AfterEach
    void tearDown() {
        ratingRepository.deleteAll();
        memberRepository.deleteAll();
    }

    private ResultActions postMovieRecord() throws Exception {
        return mockMvc.perform(post("/movie-records")
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new CreateMovieRecordRequest(550L, 5, "무결성 테스트", true))));
    }

    @Test
    @DisplayName("즐겨찾기 저장이 중복 제약으로 실패하면 409와 FAVORITE409_1을 응답하고 평점도 롤백된다")
    void duplicateFavoriteConstraintRollsBack() throws Exception {
        given(favoriteRepository.save(any(Favorite.class))).willThrow(new DataIntegrityViolationException(
                "중복 키",
                new SQLException("Duplicate entry '1-550' for key 'favorite.uk_favorite_member_movie'", "23000", 1062)));

        postMovieRecord()
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FAVORITE409_1"));

        assertThat(ratingRepository.count()).isZero();
    }

    @Test
    @DisplayName("즐겨찾기 저장이 중복이 아닌 무결성 오류로 실패하면 400과 COMMON4002를 응답하고 평점도 롤백된다")
    void nonDuplicateIntegrityErrorRollsBack() throws Exception {
        given(favoriteRepository.save(any(Favorite.class))).willThrow(new DataIntegrityViolationException(
                "값 초과",
                new SQLException("Data too long for column 'movie_id' at row 1", "22001", 1406)));

        postMovieRecord()
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4002"));

        assertThat(ratingRepository.count()).isZero();
    }
}