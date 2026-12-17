# 위젯을 누르면 어떤 일이 생기나요?

**변경 전 기록 · 2026년 12월 17일 · [bc0040013](https://github.com/nostalgia112/fga-modifieded/tree/bc0040013)**

FGA는 게임 화면을 읽고 조작하는 도우미입니다. FGO는 게임입니다. 서비스가 켜지면 게임 위에 도우미 버튼을 띄울 수 있습니다. 자동 전투를 시작하려면 별도로 재생을 눌러야 합니다.

아래 그림은 이 버전의 원클릭 실행과 연결된 기능을 보여 줍니다. 마름모는 조건에 따라 갈라지는 지점입니다. **주황색**은 Android의 화면 녹화 또는 공유 승인 창입니다.

## 1. 홈 화면에서 누른 버튼

~~~mermaid
flowchart TD
    A([홈 화면]) --> B{누른 곳}
    B -->|서비스 OFF| C{초기 설정 완료?}
    C -->|아니요| D[설정 후 위젯 다시 누르기]
    C -->|예| E[① 화면 읽기 준비로 이동]
    B -->|서비스 ON| F[서비스 중지]
    F --> G[설정에 따라 로그 수집도 중지]
    B -->|열쇠| H[④ 로그 수집만 켜거나 끄기]
    B -->|계정 카드| I[해당 계정 정보 열기]
    B -->|위아래 화살표| J[다른 계정의 AP 표시]
~~~

두 위젯의 서비스 버튼은 같은 일을 합니다. AP는 게임에서 퀘스트에 쓸 수 있는 행동력입니다. 열쇠는 로그 수집 기능과 버튼 표시를 켜고 위젯 폭이 충분할 때 보입니다.

## 2. ① 화면 읽기 준비

~~~mermaid
flowchart TD
    A([서비스 시작 요청]) --> B{다른 앱 위에 표시 가능?}
    B -->|아니요| Z[권한 또는 설정 확인]
    B -->|예| C{Shizuku 사용 설정?}
    C -->|예| D{Shizuku 실행 및 승인 완료?}
    D -->|아니요| Z
    D -->|예| E[Shizuku로 화면과 터치 처리]
    C -->|아니요| F{접근성 서비스가 켜졌나요?}
    F -->|아니요| Z
    F -->|예| G{루트 스크린샷 사용?}
    G -->|예| H[루트로 화면 읽기]
    G -->|아니요| I[Android 기본 화면 공유]
    E --> J[저장 폴더 확인 및 필요시 알림 요청]
    H --> J
    I --> J
    J --> K{기본 화면 공유이며 새 승인이 필요한가요?}
    K -->|예| L{화면 녹화 또는 공유 승인}
    L -->|취소| M([게임을 열지 않음])
    L -->|허용| N[서비스 시작 및 캡처 준비]
    K -->|아니요| N
    N --> O[② 게임 열기로 이동]
    style L fill:#ffdfab,color:#492500,stroke:#c56c00
~~~

화면 읽기는 FGA가 현재 버튼과 글자를 찾는 데 씁니다. 동영상 파일을 저장하는 설정과 별개입니다. Shizuku는 FGA에 화면 읽기와 터치 권한을 제공하는 별도 앱입니다. 두 방법을 모두 켜면 Shizuku가 우선합니다. 루트 관리자의 허용 창은 별도로 나올 수 있습니다.

## 3. ② 게임 열기

~~~mermaid
flowchart TD
    A([서비스 켜짐]) --> B{로그 수집을 함께 쓰나요?}
    B -->|예| C[이용 동의와 필요한 VPN 승인 처리]
    B -->|아니요| D{위젯으로 시작한 지 3분 이내?}
    C --> D
    D -->|아니요 또는 앱에서 직접 시작| Z([게임 자동 실행 없음])
    D -->|예| E{화면 읽기 준비 완료?}
    E -->|아니요| F[오류 안내 후 FGA 화면 유지]
    E -->|예| G{게임 서버 설정}
    G -->|한국 또는 공식 일본| H{지정한 앱 실행 가능?}
    H -->|예| I[해당 게임 열기]
    H -->|아니요| Z
    G -->|자동 감지| J{실행 가능한 한그오와 일그오 개수}
    J -->|없음| Z
    J -->|하나| I
    J -->|둘| K[직접 하나 선택]
    K --> I
    I --> L([③ 재생 버튼 대기])
~~~

서비스가 ON이어도 화면 읽기 준비가 실패할 수 있습니다. 이때는 권한을 확인한 뒤 서비스를 껐다 켭니다. 로그 수집용 VPN 승인은 화면 녹화와 별개입니다.

## 4. ③ 게임 위 도우미 버튼

~~~mermaid
flowchart TD
    A([재생 누름]) --> B{기본 화면 공유가 끊겼나요?}
    B -->|예| C{화면 녹화 또는 공유 재승인}
    C -->|거절| D([자동 조작 시작 안 함])
    C -->|허용| E{화면 읽기 가능?}
    B -->|아니요 또는 루트나 Shizuku| E
    E -->|아니요| D
    E -->|예| F[실행할 작업 선택 및 시작]
    F --> G[게임 화면을 읽고 필요한 동작 수행]
    G --> H{동작}
    H -->|일시 정지| I[대기]
    I -->|재개| G
    H -->|계속| G
    H -->|중지 또는 완료| J([작업 종료])
    style C fill:#ffdfab,color:#492500,stroke:#c56c00
~~~

## 5. ④ 로그 수집과 계정 위젯

~~~mermaid
flowchart TD
    A([열쇠 누름]) --> B{이미 수집 중?}
    B -->|예| C([수집 중지])
    B -->|아니요| D{동의와 연결 준비 완료?}
    D -->|아니요| E[FGA에서 설정과 필요한 VPN 승인 확인]
    E -->|준비 완료| F[로그 수집 시작]
    D -->|예| F
    F --> G[수집된 계정 정보 갱신]
    G --> H[위젯에 이름과 AP 및 회복 시간 표시]
~~~

이 버튼은 게임 실행을 요청하지 않습니다. 앱의 자동 시작 설정은 별도로 작동합니다.

### 코드에서 확인한 위치

- [홈 화면 버튼과 시작 요청](../../app/src/main/java/io/github/fate_grand_automata/widget/WidgetLaunch.kt)
- [서비스 시작 및 게임 실행 조건](../../app/src/main/java/io/github/fate_grand_automata/ui/main/MainScreen.kt)
- [화면 읽기 방식 선택](../../app/src/main/java/io/github/fate_grand_automata/runner/ScreenshotServiceHolder.kt)
- [재생 버튼과 재승인](../../app/src/main/java/io/github/fate_grand_automata/runner/ScriptRunnerOverlay.kt)
- [게임 서버 선택](../../app/src/main/java/io/github/fate_grand_automata/widget/WidgetGameLaunch.kt)
- [로그 수집 버튼](../../app/src/main/java/io/github/fate_grand_automata/widget/WidgetCapture.kt)
