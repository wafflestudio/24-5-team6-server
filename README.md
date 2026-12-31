# 24-5-team6-server
와플스튜디오 24.5기 6팀 server

## 서버 실행 방법
### JDK 25 환경이 설치되어 있는 경우
`gradlew` 또는 `gradlew.bat`을 사용할 수 있습니다.

### JDK 25 환경이 설치되어 있지 않을 경우
Docker를 통해 서버를 실행합니다. Docker가 설치되어 있어야 합니다.

서버를 실행하려면 아래 명령어를 입력합니다. `http://127.0.0.1:8080`으로 접속할 수 있습니다.
``` shell
docker compose up -d
```

서버를 종료하려면 아래 명령어를 입력합니다. DB를 초기화 하려면 `-v` 옵션을 추가합니다.
``` shell
docker compose down
```