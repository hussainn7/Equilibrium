# How the scores work

Nothing here is secret. Every score is a short formula you can read, check and argue with. iOS and Android share the same test data (`shared/fixtures`), so the same nights give the same numbers on both.

These are wellness estimates. They are not medical advice and cannot diagnose anything.

## Your usual

Most numbers mean little on their own, so Equilibrium compares you with yourself: the average and spread of your last 30 nights. It starts comparing after 3 nights and trusts the result after 5. Until then the app says it is still learning.

The band called "your usual" in charts covers the middle of your last 30 days: from the 20th to the 80th percentile, once there is a week of values. Vitals use a wider one, your average ± 1.65 standard deviations, so that only unusual nights stand out.

## Recovery (1–99)

How last night compares with your usual.

| Part | Weight | Goes up when |
| --- | --- | --- |
| Heart rate variability | 40 % | it is above your usual (compared on a log scale) |
| Resting heart rate | 25 % | it is below your usual |
| Sleep | 25 % | you got the sleep you needed |
| Breathing rate | 10 % | it is not faster than your usual |

If a part is missing, its weight is shared among the others, and the app tells you when HRV is missing. Blood oxygen below 92 % takes off 7 points. Skin temperature far above your usual takes off 5.

65 and up is high, 45–64 is medium, below 45 is low.

Code: [`RecoveryEngine.swift`](../ios/Core/Engine/RecoveryEngine.swift)

## Load (0–100)

How much work your heart did today. Each minute counts by how far your heart rate is between resting and maximum:

| Share of that range | Zone | Points per minute |
| --- | --- | --- |
| 20–30 % | Very light | 0.5 |
| 30–45 % | Light | 1 |
| 45–60 % | Moderate | 2.5 |
| 60–72 % | Hard | 5 |
| 72–85 % | Very hard | 8 |
| 85 % and up | Max | 11 |

The sum becomes `100 × (1 − e^(−points / 450))`, so each extra point is harder to earn. Maximum heart rate is `208 − 0.7 × age` unless you set your own. Days without minute-by-minute heart rate are estimated from workouts and steps, plus the everyday movement your measured days usually show. The app marks them as an estimate.

Code: [`LoadEngine.swift`](../ios/Core/Engine/LoadEngine.swift)

## Balance

The idea the app is named after: what you ask of your body should follow how well it has recovered.

Today's range is centered on `your average load × (0.3 + 1.5 × recovery / 100)`, 9 points either side. The average covers your last 28 days, rest days included.

- **Below the range:** there is room to do more.
- **Inside it:** you are in balance.
- **Above it:** you have done more than today's recovery suggests.

Code: [`BalanceEngine.swift`](../ios/Core/Engine/BalanceEngine.swift)

## Sleep (0–100)

Time asleep, naps included, divided by the sleep you needed.

Need is your base (7 h 36 min unless you change it) plus a fifth of your sleep debt, at most one extra hour. Debt fades by 15 % a day, so one bad week does not follow you for a month.

Regularity compares your bed and wake times with the four nights before.

Code: [`SleepEngine.swift`](../ios/Core/Engine/SleepEngine.swift)

## Vitals

HRV, resting heart rate, breathing rate, blood oxygen and skin temperature, each against your usual range (average ± 1.65 standard deviations, with a minimum width so steady people don't get false alarms).

You only get a heads-up when two are outside their range on the same day, or the same one is outside two days in a row. High HRV never counts.

Code: [`VitalsEngine.swift`](../ios/Core/Engine/VitalsEngine.swift)

## Notes

Log things like alcohol, a late meal or stress. After at least 3 days with something and 3 days without, the app shows the difference in average recovery. Days you didn't log are left out. It is a pattern in your data, not proof of a cause.

Code: [`JournalEngine.swift`](../ios/Core/Engine/JournalEngine.swift)
