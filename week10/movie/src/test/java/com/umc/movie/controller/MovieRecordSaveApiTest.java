package com.umc.movie.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc.movie.dto.CreateMovieRecordRequest;
import com.umc.movie.entity.Favorite;
import com.umc.movie.entity.Member;
import com.umc.movie.entity.Rating;
import com.umc.movie.repository.FavoriteRepository;
import com.umc.movie.repository.MemberRepository;
import com.umc.movie.repository.RatingRepository;
import com.umc.movie.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MovieRecordSaveApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RatingRepository ratingRepository;

    @Autowired
    private FavoriteRepository favoriteRepository;

    @Autowired
    private JwtUtil jwtUtil;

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

    private ResultActions postMovieRecord(CreateMovieRecordRequest request) throws Exception {
        return mockMvc.perform(post("/movie-records")
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
    }

    @Test
    @DisplayName("즐겨찾기도 추가하면 평점과 즐겨찾기가 각각 저장되고 응답 ID가 저장 결과와 일치한다")
    void createMovieRecordWithFavorite() throws Exception {
        ResultActions result = postMovieRecord(new CreateMovieRecordRequest(550L, 5, "다시 보고 싶은 영화", true));

        assertThat(ratingRepository.count()).isEqualTo(1);
        assertThat(favoriteRepository.count()).isEqualTo(1);

        Rating savedRating = ratingRepository.findAll().get(0);
        Favorite savedFavorite = favoriteRepository.findAll().get(0);

        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.result.rating.ratingId").value(savedRating.getRatingId()))
                .andExpect(jsonPath("$.result.rating.movieId").value(550))
                .andExpect(jsonPath("$.result.rating.score").value(5))
                .andExpect(jsonPath("$.result.favorite.favoriteId").value(savedFavorite.getFavoriteId()))
                .andExpect(jsonPath("$.result.favorite.movieId").value(550));
    }

    @Test
    @DisplayName("즐겨찾기를 추가하지 않으면 평점만 저장되고 응답의 favorite은 null이다")
    void createMovieRecordWithoutFavorite() throws Exception {
        postMovieRecord(new CreateMovieRecordRequest(550L, 5, "다시 보고 싶은 영화", false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.rating.movieId").value(550))
                .andExpect(jsonPath("$.result.favorite").value(nullValue()));

        assertThat(ratingRepository.count()).isEqualTo(1);
        assertThat(favoriteRepository.count()).isZero();
    }

    @ParameterizedTest(name = "별점이 {0}점이면 201로 저장된다")
    @ValueSource(ints = {1, 5})
    void createMovieRecordWithBoundaryScore(int score) throws Exception {
        postMovieRecord(new CreateMovieRecordRequest(550L, score, "경계값 테스트", false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.rating.score").value(score));

        assertThat(ratingRepository.count()).isEqualTo(1);
    }

    @ParameterizedTest(name = "movieId={0}, score={1}, addToFavorites={2}이면 400과 COMMON4001을 응답하고 아무것도 저장하지 않는다")
    @CsvSource(nullValues = "null", value = {
            "550, 0, true",
            "550, 6, true",
            "0, 5, true",
            "550, 5, null"
    })
    void createMovieRecordWithInvalidInput(Long movieId, Integer score, Boolean addToFavorites) throws Exception {
        postMovieRecord(new CreateMovieRecordRequest(movieId, score, "경계값 테스트", addToFavorites))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(ratingRepository.count()).isZero();
        assertThat(favoriteRepository.count()).isZero();
    }

    @Test
    @DisplayName("같은 영화에 평점이 이미 있으면 409와 RATING409_1을 응답하고 평점이 추가되지 않는다")
    void createMovieRecordWhenRatingDuplicated() throws Exception {
        postMovieRecord(new CreateMovieRecordRequest(550L, 5, "처음 기록", false))
                .andExpect(status().isCreated());

        postMovieRecord(new CreateMovieRecordRequest(550L, 4, "두 번째 기록", false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RATING409_1"));

        assertThat(ratingRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("토큰 없이 영화 기록을 저장하면 401과 AUTH401_2를 응답하고 아무것도 저장하지 않는다")
    void createMovieRecordWithoutToken() throws Exception {
        mockMvc.perform(post("/movie-records")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateMovieRecordRequest(550L, 5, "토큰 없음", true))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH401_2"));

        assertThat(ratingRepository.count()).isZero();
        assertThat(favoriteRepository.count()).isZero();
    }

    @Test
    @DisplayName("후기가 501자면 400과 COMMON4001을 응답하고 아무것도 저장하지 않는다")
    void createMovieRecordWithTooLongComment() throws Exception {
        postMovieRecord(new CreateMovieRecordRequest(550L, 5, "가".repeat(501), true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4001"));

        assertThat(ratingRepository.count()).isZero();
        assertThat(favoriteRepository.count()).isZero();
    }
}