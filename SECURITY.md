# Security Policy

## Supported versions

Nocturne Music ships regular updates, so only the latest release receives security fixes. If you are on an older build, update from the [Releases](https://github.com/Sloth2404/Nocturne/releases) page before reporting.

| Version | Supported |
|---|---|
| Latest release | Yes |
| Older releases | No |
| Debug / source builds | Best effort |

## Reporting a vulnerability

**Please do not open a public issue, discussion, or pull request for a security problem.**

Report it privately through GitHub: go to the repository's **Security** tab and click **Report a vulnerability** (or contact [@Sloth2404](https://github.com/Sloth2404)). Only the maintainers can see private security advisories.

Please include:
- What the problem is and what impact it could have
- The affected component and app version
- Steps to reproduce, or a minimal proof of concept
- Any suggested fix or mitigation if known

Nocturne Music is maintained independently. We aim to acknowledge reports promptly, evaluate severity, and ship fixes in the next release where possible. Reporters will be credited in release notes unless they prefer to remain anonymous.

## Scope

In scope:
- The Nocturne Music Android application in this repository (including native `libFLAC` JNI bindings under `app/src/main/cpp`)
- How Nocturne Music stores and handles local credentials, tokens, WebDAV/SMB settings, and backup archives
- Official build configuration and release artifacts published on this repository's Releases page

Out of scope:
- Vulnerabilities in third-party services Nocturne Music communicates with (YouTube, Spotify, lyrics providers, etc.) — report those directly to the respective service
- Unofficial builds from third-party forks, mirrors, or external app stores
- Attacks requiring a rooted device or physical access to an unlocked device
- Outdated dependencies without a demonstrable exploit against Nocturne Music

## Safe harbor

We will not pursue or support legal action against anyone who researches security issues in good faith under this policy: stay within scope, do not access or alter other users' data, and allow reasonable time to resolve the issue before public disclosure.
