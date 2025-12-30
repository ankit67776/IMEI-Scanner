# Contributing to iPhone Box Scanner

Thank you for your interest in contributing to iPhone Box Scanner! This document provides guidelines and instructions for contributing.

## 📋 Table of Contents

- [Code of Conduct](#code-of-conduct)
- [Getting Started](#getting-started)
- [Development Setup](#development-setup)
- [How to Contribute](#how-to-contribute)
- [Coding Standards](#coding-standards)
- [Testing Guidelines](#testing-guidelines)
- [Pull Request Process](#pull-request-process)
- [Reporting Bugs](#reporting-bugs)
- [Suggesting Features](#suggesting-features)

## 🤝 Code of Conduct

### Our Pledge

We are committed to providing a welcoming and inclusive environment for all contributors, regardless of experience level, gender, identity, race, religion, or any other characteristic.

### Expected Behavior

- Be respectful and considerate
- Welcome newcomers and help them get started
- Focus on constructive feedback
- Accept responsibility for mistakes

### Unacceptable Behavior

- Harassment or discrimination
- Trolling or insulting comments
- Publishing others' private information
- Other unprofessional conduct

## 🚀 Getting Started

### Prerequisites

- Android Studio (latest stable version)
- JDK 11 or higher
- Git
- Basic knowledge of Kotlin and Android development
- Google Cloud Platform account (for testing Sheets integration)

### First Contribution

1. **Find an Issue**: Look for issues labeled `good first issue` or `help wanted`
2. **Ask Questions**: Comment on the issue if you need clarification
3. **Fork & Branch**: Create a fork and work on a feature branch
4. **Submit PR**: Once ready, submit a pull request

## 💻 Development Setup

### 1. Fork and Clone

```bash
# Fork the repository on GitHub
# Then clone your fork
git clone https://github.com/YOUR-USERNAME/iphone-box-scanner.git
cd iphone-box-scanner
```

### 2. Setup Upstream Remote

```bash
git remote add upstream https://github.com/ORIGINAL-OWNER/iphone-box-scanner.git
git fetch upstream
```

### 3. Create Feature Branch

```bash
git checkout -b feature/your-feature-name
```

### 4. Setup Google Cloud (for Sheets testing)

Follow the setup instructions in README.md to configure your Google Cloud project for testing.

### 5. Install Dependencies

Open the project in Android Studio and let it sync the Gradle dependencies.

## 🛠️ How to Contribute

### Types of Contributions

We welcome the following types of contributions:

1. **Bug Fixes**: Fix issues reported in GitHub Issues
2. **Features**: Implement new features (discuss first in an issue)
3. **Documentation**: Improve README, comments, or add examples
4. **Testing**: Add or improve test coverage
5. **Performance**: Optimize existing code
6. **UI/UX**: Improve user interface and experience

### Contribution Workflow

1. **Check Existing Issues**: See if your idea/bug is already reported
2. **Create Issue** (if needed): Describe what you want to work on
3. **Get Approval**: Wait for maintainer feedback before starting work
4. **Implement**: Write your code following our standards
5. **Test**: Ensure all tests pass and add new tests if needed
6. **Document**: Update relevant documentation
7. **Submit PR**: Create a pull request with clear description

## 📝 Coding Standards

### Kotlin Style Guide

Follow the [official Kotlin style guide](https://kotlinlang.org/docs/coding-conventions.html) with these specifics:

#### Naming Conventions

```kotlin
// Classes: PascalCase
class IPhoneBoxScanner

// Functions/Variables: camelCase
fun extractModel(text: String): String?
val modelNumber: String?

// Constants: UPPER_SNAKE_CASE
companion object {
    private const val TAG = "IPhoneBoxScanner"
    private const val MAX_RETRIES = 3
}

// XML IDs: snake_case
android:id="@+id/btn_sign_in"
```

#### Code Structure

```kotlin
class MyClass {
    // 1. Companion object
    companion object {
        private const val TAG = "MyClass"
    }
    
    // 2. Properties
    private var myProperty: String = ""
    
    // 3. Init blocks
    init {
        // Initialization
    }
    
    // 4. Public functions
    fun publicFunction() {}
    
    // 5. Private functions
    private fun privateFunction() {}
}
```

#### Comments

```kotlin
/**
 * Extracts iPhone model name from OCR text.
 * 
 * Uses multiple pattern matching strategies to identify the model.
 * 
 * @param text The OCR extracted text
 * @return Model name (e.g., "iPhone 16 Pro Max") or null if not found
 */
fun extractModel(text: String): String? {
    // Implementation
}
```

### Best Practices

1. **Keep functions small**: Ideally < 20 lines
2. **Single Responsibility**: Each function does one thing well
3. **Avoid magic numbers**: Use named constants
4. **Error handling**: Always handle exceptions gracefully
5. **Logging**: Use appropriate log levels (DEBUG, INFO, ERROR)
6. **Null safety**: Leverage Kotlin's null safety features

### Code Example

**Good:**
```kotlin
private fun extractCapacity(text: String): String? {
    val patterns = listOf(
        Regex(",\\s*(\\d+\\s*(?:GB|TB))"),
        Regex("\\b(\\d+\\s*(?:GB|TB))\\b")
    )
    
    for (pattern in patterns) {
        val match = pattern.find(text)
        if (match != null && match.groupValues.size > 1) {
            val capacity = match.groupValues[1]
                .replace("\\s+".toRegex(), "")
                .uppercase()
            
            val sizeNum = capacity.replace(Regex("[^0-9]"), "").toIntOrNull()
            if (sizeNum != null && sizeNum >= MIN_STORAGE_SIZE) {
                return capacity
            }
        }
    }
    
    return null
}
```

**Bad:**
```kotlin
fun extract(t: String): String? {
    var r: String? = null
    if (t.contains("GB")) {
        r = t.substring(t.indexOf("GB")-3, t.indexOf("GB")+2)  // Magic numbers
    }
    return r  // Fragile parsing
}
```

## 🧪 Testing Guidelines

### Required Tests

All contributions should include appropriate tests:

1. **Unit Tests**: For business logic and data extraction
2. **Integration Tests**: For API interactions
3. **UI Tests**: For user interface components

### Running Tests

```bash
# Run all tests
./gradlew test

# Run specific test
./gradlew test --tests IPhoneBoxScannerTest

# Run with coverage
./gradlew testDebugUnitTestCoverage
```

### Test Structure

```kotlin
class IPhoneBoxScannerTest {
    
    private lateinit var scanner: IPhoneBoxScanner
    
    @Before
    fun setup() {
        scanner = IPhoneBoxScanner()
    }
    
    @Test
    fun `extractCapacity should return capacity from valid text`() {
        val text = "iPhone 16 Pro, Natural Titanium, 256GB"
        val result = scanner.extractCapacity(text)
        assertEquals("256GB", result)
    }
    
    @Test
    fun `extractCapacity should return null for invalid text`() {
        val text = "No storage info here"
        val result = scanner.extractCapacity(text)
        assertNull(result)
    }
    
    @After
    fun tearDown() {
        scanner.cleanup()
    }
}
```

## 🔄 Pull Request Process

### Before Submitting

- [ ] Code follows the style guidelines
- [ ] Self-review completed
- [ ] Comments added for complex logic
- [ ] Documentation updated
- [ ] Tests added/updated and passing
- [ ] No new warnings or errors
- [ ] Branch is up to date with main

### PR Title Format

Use conventional commits:

```
feat: Add batch scanning mode
fix: Resolve color extraction for iPhone 16
docs: Update README with new features
test: Add unit tests for capacity extraction
refactor: Optimize OCR preprocessing
style: Format code according to guidelines
chore: Update dependencies
```

### PR Description Template

```markdown
## Description
Brief description of changes

## Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] Breaking change
- [ ] Documentation update

## Testing
How has this been tested?

## Screenshots (if applicable)
Add screenshots for UI changes

## Checklist
- [ ] My code follows the style guidelines
- [ ] I have performed a self-review
- [ ] I have commented my code
- [ ] I have updated the documentation
- [ ] My changes generate no new warnings
- [ ] I have added tests that prove my fix/feature works
- [ ] New and existing tests pass locally
```

### Review Process

1. **Automated Checks**: CI/CD runs tests automatically
2. **Code Review**: Maintainer reviews code within 2-3 days
3. **Feedback**: Address any requested changes
4. **Approval**: Once approved, maintainer will merge

## 🐛 Reporting Bugs

### Before Reporting

1. Check if the bug is already reported in [Issues](https://github.com/yourusername/iphone-box-scanner/issues)
2. Try to reproduce on the latest version
3. Gather necessary information

### Bug Report Template

```markdown
**Bug Description**
Clear description of the bug

**To Reproduce**
Steps to reproduce:
1. Go to '...'
2. Click on '...'
3. See error

**Expected Behavior**
What you expected to happen

**Screenshots**
If applicable, add screenshots

**Environment**
- Device: [e.g. Pixel 7]
- OS: [e.g. Android 14]
- App Version: [e.g. 2.0.0]

**Logcat Output**
```
Paste relevant logcat here
```

**Additional Context**
Any other context about the problem
```

## 💡 Suggesting Features

### Feature Request Template

```markdown
**Feature Description**
Clear description of the feature

**Problem It Solves**
What problem does this feature address?

**Proposed Solution**
How would you like this implemented?

**Alternatives Considered**
Other solutions you've considered

**Additional Context**
Mockups, examples, or relevant information
```

## 📞 Communication

### Channels

- **GitHub Issues**: Bug reports, feature requests
- **Pull Requests**: Code contributions and discussions
- **Email**: [your-email@example.com] for sensitive matters

### Response Times

- **Issues**: We aim to respond within 2-3 business days
- **Pull Requests**: Initial review within 2-3 business days
- **Security Issues**: Within 24 hours

## 🏆 Recognition

Contributors will be:
- Listed in CHANGELOG.md for their contributions
- Mentioned in release notes
- Added to CONTRIBUTORS.md (if substantial contribution)

## 📚 Resources

- [Kotlin Documentation](https://kotlinlang.org/docs/home.html)
- [Android Developers](https://developer.android.com/)
- [Google ML Kit](https://developers.google.com/ml-kit)
- [Google Sheets API](https://developers.google.com/sheets/api)

## ❓ Questions?

If you have questions about contributing, feel free to:
1. Open an issue with the `question` label
2. Email the maintainers
3. Comment on relevant existing issues

---

**Thank you for contributing to iPhone Box Scanner! 🎉**

Every contribution, no matter how small, makes this project better!
