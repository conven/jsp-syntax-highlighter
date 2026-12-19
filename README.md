# JSP Syntax Highlighter

JSP syntax highlighting for IntelliJ IDEA Community Edition.

> 🇰🇷 **인텔리제이(IntelliJ) 커뮤니티(무료)에서 JSP 하이라이팅** — [한국어 설명](#한국어) · [소개 페이지 (백엔드랩)](https://backend-lab.com/tools/jsp-syntax-highlighter)

| Before (Community, no plugin) | After |
|---|---|
| ![Before](docs/screenshots/jsp-before.png) | ![After](docs/screenshots/jsp-after.png) |

## Screenshots

**JSP** — directives, tag libraries, EL, scriptlets, `<style>` and attribute code

![JSP page](docs/screenshots/jsp.png)

**MyBatis mapper XML** — SQL, `#{parameter}` / `${substitution}`, `test="..."` conditions

![MyBatis mapper](docs/screenshots/mybatis.png)

Sample files used for these: [samples/](samples/)

## Features

- **JSP directives**: `<%@ page %>`, `<%@ taglib %>`, `<%@ include %>`
- **Scriptlet delimiters**: `<% %>`, `<%= %>`, `<%! %>`
- **JSP comments**: `<%-- --%>`
- **JSTL tags**: `c:if`, `c:forEach`, `fmt:formatDate`, `spring:message`, and more
- **EL expressions**: `${...}`, `#{...}`
- **JavaScript** in `<script>` and `onclick="..."` attributes: keywords, strings, template literals, regular expressions, numbers, functions, classes, properties, common globals
- **CSS** in `<style>` and `style="..."` attributes: tag / `.class` / `#id` / `:pseudo` / `[attribute]` selectors, properties, numbers with units, colors, functions, `url()`, `!important`, at-rules, nesting
- JSP and EL inside JavaScript / CSS stay highlighted as JSP
- **MyBatis / iBatis mapper XML**: SQL in `<select>` / `<insert>` / `<update>` / `<delete>` / `<sql>` (keywords, functions, strings, numbers, comments), `#{param}` and `${substitution}` in different colors, `test="..."` conditions
- **Customizable colors** via Settings > Editor > Color Scheme > JSP

## Installation

### From JetBrains Marketplace

1. Open IntelliJ IDEA Community Edition
2. Go to **Settings** > **Plugins** > **Marketplace**
3. Search for **JSP Syntax Highlighter**
4. Click **Install** and restart the IDE

### Install from Disk

1. Download the latest release `.zip` file
2. Go to **Settings** > **Plugins** > **⚙️** > **Install Plugin from Disk...**
3. Select the downloaded `.zip` file and restart the IDE

## Build

```bash
./gradlew buildPlugin
```

The built plugin will be located in `build/distributions/`.

## Bug Reports & Suggestions

Found a bug or have a suggestion? Please [open an issue](https://github.com/conven/jsp-syntax-highlighter/issues) or contact us at [koojaeken@gmail.com](mailto:koojaeken@gmail.com).

## Links

- **Author**: 구제근 · [BackendLab](https://backend-lab.com/about)
- **Homepage**: [https://backend-lab.com](https://backend-lab.com)
- **JetBrains Marketplace**: [JSP Syntax Highlighter](https://plugins.jetbrains.com/plugin/30489-jsp-syntax-highlighter)
- **Source code**: [github.com/conven/jsp-syntax-highlighter](https://github.com/conven/jsp-syntax-highlighter)

## License

This project is licensed under the [MIT License](LICENSE).

---

## 한국어

### 인텔리제이(IntelliJ) 커뮤니티 버전에서 JSP 하이라이팅이 안 될 때

인텔리제이(IntelliJ IDEA)의 JSP 지원은 유료인 **Ultimate**에만 들어 있습니다. 무료인 **Community Edition**에서는 `.jsp` 파일의 지시문 · EL · 스크립트가 거의 한 가지 색으로 보입니다.
**JSP Syntax Highlighter**는 그 빈자리를 채우는 무료 오픈소스(MIT) 플러그인입니다.

자세한 소개와 설치 전 · 후 비교: **[backend-lab.com/tools/jsp-syntax-highlighter](https://backend-lab.com/tools/jsp-syntax-highlighter)**

### 지원 기능

- **JSP 문법** — 지시문 `<%@ page %>` · `<%@ taglib %>` · `<%@ include %>`, 스크립틀릿 `<% %>` · 표현식 `<%= %>`, JSP 주석 `<%-- --%>`
- **JSTL · Spring 태그** — `c:forEach`, `c:if`, `fmt:formatDate`, `spring:message` 등. taglib로 선언한 접두사 인식
- **EL** — `${...}`, `#{...}` (이스케이프한 `\${...}`는 EL로 보지 않음)
- **JavaScript** — `<script>` 블록과 `onclick` 같은 이벤트 속성: 키워드, 문자열, 템플릿 문자열, 정규식, 함수, 클래스
- **CSS** — `<style>` 블록과 `style="..."` 속성: 선택자, 속성, 단위, 색상, `@media`, `!important`
- **MyBatis · iBatis 매퍼 XML** — `<select>` · `<insert>` · `<update>` · `<delete>` 안의 SQL, 바인딩 `#{파라미터}`와 문자열 치환 `${치환}`을 다른 색으로, `<if test="...">` 조건식
- **편집 기능** — include 경로 Ctrl+클릭 이동, Ctrl+/ 로 JSP 주석, 스크립틀릿 접기, 닫히지 않은 `<%` 경고
- **색 바꾸기** — Settings → Editor → Color Scheme → JSP / MyBatis SQL

### 설치 방법

1. IntelliJ IDEA에서 **Settings**(`Ctrl+Alt+S`) → **Plugins**
2. **Marketplace** 탭에서 `JSP`로 검색 → **JSP Syntax Highlighter**
3. **Install** 후 IDE 재시작

또는 [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/30489-jsp-syntax-highlighter)에서 설치할 수 있습니다.

### 자주 묻는 질문

- **무료인가요?** 네, 무료이고 MIT 라이선스 오픈소스입니다.
- **Ultimate에 설치하면?** Ultimate의 기본 JSP 지원을 그대로 둡니다. JSP 지원이 없는 IDE에서만 동작합니다.
- **지원 버전은?** IntelliJ IDEA 2024.1 이상 (2025.2 Community Edition에서 확인).

버그 제보 · 기능 제안은 [GitHub 이슈](https://github.com/conven/jsp-syntax-highlighter/issues)로 남겨 주세요.

만든 사람: 구제근 · [백엔드랩 backend-lab](https://backend-lab.com/about)
