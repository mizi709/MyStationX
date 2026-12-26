# Backlog

Accepted findings that did not hold back a release. Remove an entry in the pull request that fixes it.

| ID | Level | Finding | Source |
|---|---|---|---|
| R8-01 | LOW | All broadcasts share one worker thread, so a blocked task delays the ones behind it. Seen only when blocked on purpose. | Audit 8, 0.8.7 |
| R8-02 | LOW | `boot_count` becoming available or unavailable while the phone runs is taken for a restart. | Audit 8, 0.8.7 |
| R8-03 | LOW | The model in `PrayerClockTest.randomDays` reads some state from the app instead of keeping its own. | Audit 8, 0.8.7 |
| R8-04 | LOW | Process death is imitated by clearing static fields, not by ending a process. | Audit 8, 0.8.7 |
| P-01 | LOW | The Prayer tab and the background job can download the same zone at the same time. | Audit 4, 0.8.7 |
| P-02 | LOW | `Reminders.choose` writes settings on the main thread when the user changes zone or alerts. | Integrator, 0.8.7 |

Accepted limits: a clock correction made while the phone is off, or before the first record after a restart is saved, cannot be measured. Setting the clock back more than 15 minutes plans the day again. Makers may delay alarms.
