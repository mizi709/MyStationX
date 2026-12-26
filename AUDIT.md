# Audit guide

For an AI reviewing work it did not write. Read AGENTS.md first. Review the pull request diff and the code it touches, then report. Do not edit the author's branch.

## Checklist

1. **Signing and updates:** fixed HTTPS origin, size, SHA-256, package, version and signer checks, user consent, no downgrade.
2. **Secrets and privacy:** no keys or tokens, what leaves the device, exported components and content providers, permissions.
3. **Radio:** pause always wins, calls and navigation prompts, weak signal, retry limits, sleep timer, no duplicate callbacks after a station change.
4. **Android Auto:** browse tree, icons, voice, controls. Video only when parked.
5. **Android behaviour:** API 21 to 35, foreground service rules, main-thread work, leaks, background limits.
6. **Prayer times:** correct zone, date, month end and midnight. Missing data must not show a wrong time.
7. **Data and battery:** downloads on mobile data, wake locks, polling.
8. **Tests:** does each test fail without the fix? Was any check weakened?

## Report

Post one comment on the pull request:

    Auditor: <AI name>   Commit: <full SHA>
    Verdict: PASS | CHANGES NEEDED
    Checks run: <commands and results, or "read only">

    [HIGH|MEDIUM|LOW] Short title
    Where: path/File.java:line
    How it happens: concrete steps or input, then the wrong result
    Evidence: code, test output or documentation link
    Suggested fix: ...
    Confidence: confirmed | likely | unsure

    Not checked: <what you could not verify>

- HIGH: security, data loss, crash, wrong prayer time, or radio that stops and stays stopped. MEDIUM: a feature fails in realistic use. LOW: minor.
- Report only what you can support. "No findings" is a valid result, with a list of what you checked.
- Give a new verdict if the commit changes. A PASS covers only the SHA you name.
