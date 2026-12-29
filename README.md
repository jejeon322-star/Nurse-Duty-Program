# DutyOn Check

간호관리자가 월간 엑셀 근무표의 오류를 찾고 수정 후 다시 검사하는 로컬 시제품입니다. 예를 들어 토요일 저녁에 두 명이 출근해도 두 사람 모두 A팀 차지만 가능하다면 BC팀 부족을 표시합니다.

[검사기 기획서와 완료 조건](docs/CHECK.md) · [데이터 설계와 16주 계획](docs/DESIGN.md) · [개발 원칙](AGENTS.md) · [자동 편성 기획서](docs/PRD.md) · [편성기 백로그](docs/BACKLOG.md)

## 실행

JDK 21과 Node.js 22.12 이상을 준비합니다. 저장소 루트에서 PowerShell로 실행하세요.

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
.\gradlew.bat clean test bootJar
java -jar build/libs/dutyon-check-0.1.0.jar
```

[로컬 화면](http://127.0.0.1:8321)에서 2027년 1월 가상 병동 23명의 표가 열립니다. 양식 다운로드에서 예제를 받은 뒤 일반 직원의 이틀을 E, D로 바꿔 업로드하세요. 검사 내역에서 직원 ID를 검색하면 휴식 부족을 찾을 수 있습니다. 일별 인력 탭에서는 출근자와 독립 근무가 가능한 인원을 비교합니다.

- 근무표 시트의 날짜는 문자열로 유지하세요. 전월 10일과 익월 5일의 열을 유지하고 모르는 값은 비워 둡니다. 직원 유형은 일반, 관리, 소독, 야간전담, 신규, 교육생입니다. 허용은 DE처럼 붙여 쓰고 차지 자격은 A,B,C,BC처럼 쉼표로 구분합니다. 자격이 없으면 -를 입력합니다.
- 인력 시트에는 공휴일 여부(1 또는 0), D/E/N 필요 인원과 관리·소독 연차 대체자 ID를 입력합니다. 수식 대신 값을 사용하세요. xlsx 최대 2MB, 직원 100명까지입니다.
- 판정 기준과 화면은 51병동 예시에 맞춰 고정돼 있습니다. 관리자 로그인, 병동 규칙 편집, 자동 편성, 실연차 원장 연동은 후속 작업입니다. 가상 자료만 사용하고 외부에 공개하지 마세요.

## 선택 기능인 선호 모델

두 번째 터미널에서 실행합니다. 모델 없이도 엑셀 검사가 가능합니다.

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m pytest ai -q
.\.venv\Scripts\python.exe -m ai.model
.\.venv\Scripts\python.exe -m uvicorn ai.api:app --host 127.0.0.1 --port 8322
```

선호도 실험에서 두 가상 근무표를 평가하면 저장 후 모델과 비교할 수 있습니다. 합성 모델의 출력은 시연용입니다. 설문 CSV로 별도 실험할 때는 모델 서버를 종료한 뒤 `python -m ai.model --votes votes.csv`를 실행하고 재시작합니다. 기존 로컬 모델이 교체됩니다. 직접 생성한 모델만 로드하세요.

## 개발

Java 검사는 src/main/java/kr/dutyon/check, 웹은 frontend, 학습과 추론은 ai, 검증 사례는 examples에 있습니다. 웹 변경 시 반드시 웹을 먼저 빌드하세요. 전체 검사는 Python 가상환경을 활성화한 후 Git Bash에서 `bash verify.sh`로 실행합니다.
