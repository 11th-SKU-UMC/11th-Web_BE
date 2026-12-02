package com.umc.movie.controller;
import com.umc.movie.dto.*;
import com.umc.movie.config.SwaggerConfig;
import com.umc.movie.interceptor.AuthInterceptor;
import com.umc.movie.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController @RequiredArgsConstructor @RequestMapping("/members")
@Tag(name = "회원", description = "회원가입과 내 정보 API")
public class MemberController {
 private final MemberService memberService;
 @Operation(summary="내 정보 조회", description="로그인한 회원의 이메일, 닉네임, 가입 시각을 조회합니다. Authorization Bearer 토큰이 필요합니다. 실패 시 401 AUTH401_2를 반환합니다.")
 @SecurityRequirement(name = SwaggerConfig.BEARER_AUTH)
 @GetMapping("/me") public ResponseEntity<ApiResponse<MemberInfoResponse>> getMyInfo(@RequestAttribute(AuthInterceptor.MEMBER_ID) Long memberId) {
  return ResponseEntity.ok(ApiResponse.ok("회원 정보를 조회했습니다.",memberService.getMyInfo(memberId)));
 }
 @Operation(summary="내 정보 수정", description="로그인한 회원의 닉네임을 수정합니다. Authorization Bearer 토큰이 필요합니다. 닉네임 중복 시 409 MEMBER409_1을 반환합니다.")
 @SecurityRequirement(name = SwaggerConfig.BEARER_AUTH)
 @PatchMapping("/me") public ResponseEntity<ApiResponse<MemberInfoResponse>> updateMyInfo(@RequestAttribute(AuthInterceptor.MEMBER_ID) Long memberId,@Valid @RequestBody MemberUpdateRequest request) {
  return ResponseEntity.ok(ApiResponse.ok("회원 정보를 수정했습니다.",memberService.updateMyInfo(memberId,request)));
 }
 @Operation(summary="닉네임 중복 확인", description="닉네임 사용 가능 여부를 조회합니다. 토큰이 필요 없는 공개 API입니다.")
 @GetMapping("/nickname/{nickname}") public ApiResponse<NicknameCheckResponse> checkNickname(@PathVariable String nickname) { return ApiResponse.ok("닉네임 중복 확인에 성공했습니다.",memberService.checkNickname(nickname)); }
 @Operation(summary="이메일 중복 확인", description="이메일 사용 가능 여부를 조회합니다. 토큰이 필요 없는 공개 API입니다.")
 @GetMapping("/email/{email}") public ApiResponse<EmailCheckResponse> checkEmail(@PathVariable String email) { return ApiResponse.ok("이메일 중복 확인에 성공했습니다.",memberService.checkEmail(email)); }
 @Operation(summary="회원가입", description="이메일, 비밀번호, 닉네임으로 회원을 등록합니다. 토큰이 필요 없는 공개 API입니다. 이메일 중복은 409 MEMBER4091, 닉네임 중복은 409 MEMBER4092를 반환합니다.")
 @PostMapping public ResponseEntity<ApiResponse<MemberResponse>> signUp(@Valid @RequestBody SignUpRequest request) { return ResponseEntity.status(201).body(ApiResponse.created("회원가입에 성공했습니다.",memberService.signUp(request))); }
}
