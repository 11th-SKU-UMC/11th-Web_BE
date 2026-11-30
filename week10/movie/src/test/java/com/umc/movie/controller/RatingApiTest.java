package com.umc.movie.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc.movie.dto.CreateRatingRequest;
import com.umc.movie.entity.Member;
import com.umc.movie.repository.MemberRepository;
import com.umc.movie.repository.RatingRepository;
import com.umc.movie.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import com.umc.movie.dto.UpdateRatingRequest;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RatingApiTest {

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

    private String authorizationHeader;

    private Long memberId;

    @BeforeEach
    void setUp() {
        Member member = memberRepository.save(Member.builder()
                .email("challenger@umc.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .nickname("영화조아")
                .build());

        memberId = member.getMemberId();

        authorizationHeader = "Bearer " + jwtUtil.createAccessToken(member.getMemberId(), member.getEmail());
    }

    private ResultActions postRating(CreateRatingRequest request) throws Exception {
        return mockMvc.perform(post("/ratings")
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
    }

    @Test
    @DisplayName("토큰 없이 평점을 등록하면 401과 AUTH401_2를 응답하고 평점은 저장되지 않는다")
    void createRatingWithoutToken() throws Exception {
        mockMvc.perform(post("/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateRatingRequest(550L, 5, "인생 영화"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("AUTH401_2"));

        assertThat(ratingRepository.count()).isZero();
    }

    @Test
    @DisplayName("토큰을 담아 평점을 등록하면 201과 저장된 평점 정보를 응답한다")
    void createRating() throws Exception {
        postRating(new CreateRatingRequest(550L, 5, "인생 영화"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.result.movieId").value(550))
                .andExpect(jsonPath("$.result.score").value(5))
                .andExpect(jsonPath("$.result.comment").value("인생 영화"));

        assertThat(ratingRepository.count()).isEqualTo(1);
    }

    @ParameterizedTest(name = "별점이 {0}점이면 201로 등록된다")
    @ValueSource(ints = {1, 5})
    void createRatingWithBoundaryScore(int score) throws Exception {
        postRating(new CreateRatingRequest(550L, score, "경계값 테스트"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.score").value(score));

        assertThat(ratingRepository.count()).isEqualTo(1);
    }

    @ParameterizedTest(name = "별점이 {0}이면 400과 COMMON4001을 응답하고 저장하지 않는다")
    @NullSource
    @ValueSource(ints = {0, 6})
    void createRatingWithInvalidScore(Integer score) throws Exception {
        postRating(new CreateRatingRequest(550L, score, "경계값 테스트"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(ratingRepository.count()).isZero();
    }

    @Test
    @DisplayName("후기가 500자면 201로 등록된다")
    void createRatingWithMaxLengthComment() throws Exception {
        postRating(new CreateRatingRequest(550L, 5, "가".repeat(500)))
                .andExpect(status().isCreated());

        assertThat(ratingRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("후기가 501자면 400과 COMMON4001을 응답하고 저장하지 않는다")
    void createRatingWithTooLongComment() throws Exception {
        postRating(new CreateRatingRequest(550L, 5, "가".repeat(501)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(ratingRepository.count()).isZero();
    }

    @Test
    @DisplayName("movieId가 없으면 400과 COMMON4001을 응답하고 저장하지 않는다")
    void createRatingWithoutMovieId() throws Exception {
        postRating(new CreateRatingRequest(null, 5, "경계값 테스트"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(ratingRepository.count()).isZero();
    }

    @Test
    @DisplayName("유저별 평점을 조회하면 200과 공통 응답 형식으로 평점 목록을 응답한다")
    void getMemberRatings() throws Exception {
        postRating(new CreateRatingRequest(550L, 5, "인생 영화"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/members/{memberId}/ratings", memberId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("COMMON200"))
                .andExpect(jsonPath("$.result.totalElements").value(1))
                .andExpect(jsonPath("$.result.content[0].movieId").value(550));
    }

    @Test
    @DisplayName("평점이 없는 회원을 조회하면 200과 빈 목록을 공통 응답 형식으로 응답한다")
    void getMemberRatingsWhenEmpty() throws Exception {
        mockMvc.perform(get("/members/{memberId}/ratings", memberId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.result.content").isEmpty());
    }

    @Test
    @DisplayName("JSON 형식이 깨진 본문을 보내면 400과 COMMON4001을 공통 응답 형식으로 응답한다")
    void createRatingWithMalformedJson() throws Exception {
        mockMvc.perform(post("/ratings")
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("COMMON4001"));
    }

    @Test
    @DisplayName("유저별 평점은 해당 회원 것만 최신순으로 페이지를 나눠 응답한다")
    void getMemberRatingsWithPaging() throws Exception {
        Member other = memberRepository.save(Member.builder()
                .email("other@umc.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .nickname("다른회원")
                .build());
        String otherHeader = "Bearer " + jwtUtil.createAccessToken(other.getMemberId(), other.getEmail());
        mockMvc.perform(post("/ratings")
                        .header(HttpHeaders.AUTHORIZATION, otherHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateRatingRequest(999L, 3, "다른 회원 평점"))))
                .andExpect(status().isCreated());

        postRating(new CreateRatingRequest(550L, 5, "첫 번째")).andExpect(status().isCreated());
        postRating(new CreateRatingRequest(551L, 4, "두 번째")).andExpect(status().isCreated());
        postRating(new CreateRatingRequest(552L, 3, "세 번째")).andExpect(status().isCreated());

        mockMvc.perform(get("/members/{memberId}/ratings", memberId)
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalElements").value(3))
                .andExpect(jsonPath("$.result.content.length()").value(1))
                .andExpect(jsonPath("$.result.content[0].movieId").value(552))
                .andExpect(jsonPath("$.result.hasNext").value(true));

        mockMvc.perform(get("/members/{memberId}/ratings", memberId)
                        .param("page", "2")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.content[0].movieId").value(550))
                .andExpect(jsonPath("$.result.hasNext").value(false));
    }

    private Long createRatingAndGetId() throws Exception {
        String body = postRating(new CreateRatingRequest(550L, 5, "인생 영화"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("result").path("ratingId").asLong();
    }

    private String createOtherMemberHeader() {
        Member other = memberRepository.save(Member.builder()
                .email("other@umc.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .nickname("다른회원")
                .build());
        return "Bearer " + jwtUtil.createAccessToken(other.getMemberId(), other.getEmail());
    }

    @Test
    @DisplayName("내 평점을 수정하면 200과 수정된 별점을 응답한다")
    void updateMyRating() throws Exception {
        Long ratingId = createRatingAndGetId();

        mockMvc.perform(patch("/ratings/{ratingId}", ratingId)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRatingRequest(3, "다시 보니 보통"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON200"))
                .andExpect(jsonPath("$.result.score").value(3));
    }

    @Test
    @DisplayName("내 평점을 삭제하면 200을 응답하고 평점이 지워진다")
    void deleteMyRating() throws Exception {
        Long ratingId = createRatingAndGetId();

        mockMvc.perform(delete("/ratings/{ratingId}", ratingId)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON200"));

        assertThat(ratingRepository.count()).isZero();
    }

    @Test
    @DisplayName("남의 평점을 수정하면 403과 RATING403_1을 응답한다")
    void updateOthersRating() throws Exception {
        Long ratingId = createRatingAndGetId();

        mockMvc.perform(patch("/ratings/{ratingId}", ratingId)
                        .header(HttpHeaders.AUTHORIZATION, createOtherMemberHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRatingRequest(1, "몰래 수정"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RATING403_1"));
    }

    @Test
    @DisplayName("남의 평점을 삭제하면 403과 RATING403_1을 응답하고 평점은 남아 있다")
    void deleteOthersRating() throws Exception {
        Long ratingId = createRatingAndGetId();

        mockMvc.perform(delete("/ratings/{ratingId}", ratingId)
                        .header(HttpHeaders.AUTHORIZATION, createOtherMemberHeader()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("RATING403_1"));

        assertThat(ratingRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("없는 평점을 수정하면 404와 RATING404_1을 응답한다")
    void updateMissingRating() throws Exception {
        mockMvc.perform(patch("/ratings/{ratingId}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRatingRequest(3, "없는 평점"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RATING404_1"));
    }

    @Test
    @DisplayName("없는 평점을 삭제하면 404와 RATING404_1을 응답한다")
    void deleteMissingRating() throws Exception {
        mockMvc.perform(delete("/ratings/{ratingId}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RATING404_1"));
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    @DisplayName("수정할 별점이 6이면 400과 COMMON4001을 응답한다")
    void updateRatingWithInvalidScore() throws Exception {
        Long ratingId = createRatingAndGetId();

        mockMvc.perform(patch("/ratings/{ratingId}", ratingId)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateRatingRequest(6, "범위 밖"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));
    }
}