# 실습 6: 중복 방지 회귀 테스트 확인

`FavoriteService.create`의 중복 검사 블록을 잠시 주석 처리한 뒤 아래 명령으로 즐겨찾기 테스트를 실행했습니다.

```bash
./gradlew test --tests '*FavoriteServiceTest' --tests '*FavoriteApiTest'
```

중복 등록 단위 테스트와 통합 테스트가 실패하고, 단위 테스트의 정상 등록 케이스도 중복 검사 stub 미사용으로 Mockito strict-stubbing 오류가 발생하는 것을 확인했습니다. 테스트가 중복 방지 로직의 제거를 감지한다는 점을 확인한 뒤, 검사 코드를 원래대로 복원했습니다.

복원 후 전체 테스트를 다시 실행했고 통과했습니다.

```bash
./gradlew test
```
