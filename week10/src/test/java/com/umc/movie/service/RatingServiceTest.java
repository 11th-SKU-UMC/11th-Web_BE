package com.umc.movie.service;

import com.umc.movie.dto.CreateRatingRequest;
import com.umc.movie.dto.RatingResponse;
import com.umc.movie.dto.UpdateRatingRequest;
import com.umc.movie.entity.Member;
import com.umc.movie.entity.Rating;
import com.umc.movie.exception.ApiException;
import com.umc.movie.repository.MemberRepository;
import com.umc.movie.repository.RatingRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    @Mock
    private RatingRepository ratingRepository;

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private RatingService ratingService;

    @Test
    @DisplayName("이미 평점을 남긴 영화면 RATING409_1을 반환하고 저장하지 않는다")
    void createRatingWhenDuplicated() {
        Member member = memberWithId(1L);
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(ratingRepository.existsByMember_MemberIdAndMovieId(1L, 550L)).willReturn(true);

        assertThatThrownBy(() -> ratingService.create(1L, new CreateRatingRequest(550L, 5, "좋은 영화")))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getStatus().value()).isEqualTo(409);
                    assertThat(exception.getCode()).isEqualTo("RATING409_1");
                });

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    @DisplayName("다른 회원의 평점을 수정하면 RATING403_1을 반환하고 저장하지 않는다")
    void updateOtherMembersRating() {
        Member otherMember = memberWithId(2L);
        Rating rating = Rating.builder()
                .member(otherMember)
                .movieId(550L)
                .score(3)
                .comment("기존 후기")
                .build();
        given(ratingRepository.findById(7L)).willReturn(Optional.of(rating));

        assertThatThrownBy(() -> ratingService.update(1L, 7L, new UpdateRatingRequest(5, "수정 후기")))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getStatus().value()).isEqualTo(403);
                    assertThat(exception.getCode()).isEqualTo("RATING403_1");
                });

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    private Member memberWithId(Long memberId) {
        Member member = new Member("challenger" + memberId + "@umc.com", "encoded-password", "영화조아" + memberId);
        ReflectionTestUtils.setField(member, "memberId", memberId);
        return member;
    }
}
