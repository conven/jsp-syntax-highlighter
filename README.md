# JSP Syntax Highlighter

JSP syntax highlighting for IntelliJ IDEA Community Edition.

## Screenshots

<!-- TODO: Add screenshots -->

## Features

- **JSP directives**: `<%@ page %>`, `<%@ taglib %>`, `<%@ include %>`
- **Scriptlet delimiters**: `<% %>`, `<%= %>`, `<%! %>`
- **JSP comments**: `<%-- --%>`
- **JSTL tags**: `c:if`, `c:forEach`, `fmt:formatDate`, `spring:message`, and more
- **EL expressions**: `${...}`, `#{...}`
- **JavaScript highlighting** inside `<script>` tags
- **CSS highlighting** inside `<style>` tags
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

- **Homepage**: [https://backend-lab.com](https://backend-lab.com)
- **JetBrains Marketplace**: [JSP Syntax Highlighter](https://plugins.jetbrains.com/plugin/30489-jsp-syntax-highlighter)
- **Source code**: [github.com/conven/jsp-syntax-highlighter](https://github.com/conven/jsp-syntax-highlighter)

## License

This project is licensed under the [MIT License](LICENSE).
