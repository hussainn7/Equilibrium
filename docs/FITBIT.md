# Connect your Fitbit

Your band syncs to the Google Health app as usual. Equilibrium reads from there.

| | Android | iPhone |
| --- | --- | --- |
| Easiest way | Health Connect | Apple Health |
| Setup | allow access | allow access |
| Sleep, heart rate, resting heart rate, breathing, steps, workouts | yes | yes |
| Heart rate variability | yes | only with a direct Google connection |
| Blood oxygen | no | yes |
| Skin temperature | yes, if your band measures it | only with a direct Google connection |

This is what Google Health shares as of December 2026. Google can change it at any time.

## Android

1. In the Google Health app, open **Connections › Partner apps › Sync your favorite health apps** and press **Set up**. Allow everything.
2. In Equilibrium, choose **Health Connect** and allow access.

## iPhone

1. In the Google Health app, open **Connections › Apps and services › Apple Health** and press **Get started**.
2. In Equilibrium, choose **Apple Health** and allow access.

## iPhone: add HRV and skin temperature

Google Health doesn't write these two to Apple Health. To get them, Equilibrium can read from Google directly, using a client ID that belongs to you. It is free and takes about five minutes.

There is no shared client ID because Google limits an unverified one to 100 people, ever.

First sign in to the Google Health app once with the same Google account. Then:

1. Create a project in the [Google Cloud console](https://console.cloud.google.com/projectcreate).
2. Enable the [Google Health API](https://console.cloud.google.com/apis/library/health.googleapis.com) for it.
3. Open [Google Auth Platform](https://console.cloud.google.com/auth/overview), press **Get started**, and choose **External**.
4. Under **Data Access**, add these four scopes:
   ```
   https://www.googleapis.com/auth/googlehealth.activity_and_fitness.readonly
   https://www.googleapis.com/auth/googlehealth.health_metrics_and_measurements.readonly
   https://www.googleapis.com/auth/googlehealth.sleep.readonly
   https://www.googleapis.com/auth/googlehealth.profile.readonly
   ```
5. Under **Clients**, create a client of type **iOS**. The bundle ID is `com.hussainn7.equilibrium`, or your own if you build the app with a different one.
6. Under **Audience**, press **Publish app**. You don't need to submit it for verification. If you skip this step, Google signs you out every 7 days.
7. Copy the client ID into Equilibrium under **Settings › Where your data comes from**.

Google will warn you that the app is unverified. That is your own project: choose **Advanced**, then continue.

An iOS client ID is not a password. It contains no secret.
