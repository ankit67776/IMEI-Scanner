# Security Policy

## Supported Versions

We release patches for security vulnerabilities in the following versions:

| Version | Supported          |
| ------- | ------------------ |
| 2.0.x   | :white_check_mark: |
| < 2.0   | :x:                |

## Reporting a Vulnerability

We take the security of iPhone Box Scanner seriously. If you believe you have found a security vulnerability, please report it to us as described below.

### Where to Report

**Please do NOT report security vulnerabilities through public GitHub issues.**

Instead, please report them via email to: **[your-security-email@example.com]**

### What to Include

Please include the following information in your report:

- Type of issue (e.g., buffer overflow, SQL injection, cross-site scripting, etc.)
- Full paths of source file(s) related to the manifestation of the issue
- The location of the affected source code (tag/branch/commit or direct URL)
- Any special configuration required to reproduce the issue
- Step-by-step instructions to reproduce the issue
- Proof-of-concept or exploit code (if possible)
- Impact of the issue, including how an attacker might exploit it

### What to Expect

You should expect the following timeline:

- **Within 24 hours**: Acknowledgment of your report
- **Within 7 days**: Initial assessment and severity classification
- **Within 30 days**: Fix development and testing
- **Within 60 days**: Public disclosure (after patch is released)

### Our Commitment

- We will respond to your report within 24 hours with next steps
- We will keep you informed about the progress of the fix
- We may ask for additional information or guidance
- We will credit you in our release notes (unless you prefer to remain anonymous)

## Security Update Process

When we receive a security bug report, we will:

1. **Confirm** the problem and determine the affected versions
2. **Audit** code to find any similar problems
3. **Prepare** fixes for all supported versions
4. **Release** new versions as soon as possible
5. **Notify** users via GitHub Security Advisory

## Scope

### In Scope

The following are considered in scope for security reports:

- Authentication/Authorization bypass
- OAuth implementation issues
- Data injection attacks
- Information disclosure
- API key exposure
- Sensitive data exposure in logs
- Insecure data storage
- Insecure data transmission
- Cryptographic vulnerabilities

### Out of Scope

The following are generally considered out of scope:

- Social engineering attacks
- Physical attacks
- Denial of Service attacks
- Issues in third-party libraries (report to the library maintainers)
- Issues requiring physical access to a user's device
- Issues in configurations not recommended in our documentation

## Security Best Practices

### For Users

1. **Keep the app updated** to the latest version
2. **Use strong passwords** for your Google account
3. **Enable 2FA** on your Google account
4. **Review app permissions** regularly
5. **Don't root/jailbreak** your device
6. **Download only from official sources**

### For Contributors

1. **Never commit credentials** or API keys
2. **Use environment variables** for sensitive data
3. **Follow OWASP guidelines** for mobile app security
4. **Review code** for security issues before submitting PRs
5. **Keep dependencies updated** and monitor for vulnerabilities
6. **Use secure coding practices**

## Known Security Considerations

### Data Storage

- **OAuth tokens**: Stored securely by Google Play Services
- **Scanned data**: Stored only in Google Sheets (user-controlled)
- **No local database**: App doesn't store sensitive data locally

### Network Security

- **HTTPS only**: All network communication uses HTTPS
- **Certificate pinning**: Not implemented (relies on system trust)
- **API keys**: OAuth 2.0 tokens, not hardcoded API keys

### Permissions

The app requires the following permissions:

- **Camera**: To capture iPhone box images
- **Internet**: To upload data to Google Sheets
- **Google account access**: For OAuth authentication

### Third-Party Dependencies

We use the following trusted libraries:

- Google ML Kit (Google)
- Google Sheets API (Google)
- Google Sign-In (Google)
- AndroidX libraries (Google)

We regularly monitor these dependencies for security updates.

## Vulnerability Disclosure Policy

We follow **responsible disclosure**:

1. Security researchers give us time to fix issues
2. We credit researchers who report issues
3. We work with researchers to understand the issue
4. We release fixes before public disclosure
5. We publish security advisories after fixes are released

## Security Hall of Fame

We recognize security researchers who help us:

### 2025

*No vulnerabilities reported yet*

<!-- 
### Template for entries:
- **[Researcher Name]** - [Vulnerability Type] - [Date]
-->

## Contact

- **Security Email**: [your-security-email@example.com]
- **Security PGP Key**: [If you have one, provide it]
- **General Contact**: [your-email@example.com]

## Additional Resources

- [OWASP Mobile Security Project](https://owasp.org/www-project-mobile-security/)
- [Android Security Best Practices](https://developer.android.com/training/articles/security-tips)
- [Google OAuth 2.0 Security](https://developers.google.com/identity/protocols/oauth2/security-best-practices)

---

**Last Updated**: November 2025

**Version**: 1.0

Thank you for helping keep iPhone Box Scanner and our users safe!
