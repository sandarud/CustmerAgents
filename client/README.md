#Entgra EMM Android Agent

<a href='https://entgra.io/licenses/entgra-commercial/1.0'><img src='https://img.shields.io/badge/license-Entgra%20Commercial%20v1-blue'></a>

[![pipeline status](https://gitlab.com/entgra/android-agent/badges/master/pipeline.svg)](https://gitlab.com/entgra/android-agent/commits/master)
## Authentication modes
If you need to switch to OAuth based enrollment, add the following environment variables and restart Android studio.

    AUTHENTICATOR_IN_USE=OAUTH_AUTHENTICATOR
    HTTP_CLIENT_IN_USE=OAUTH_HTTP_CLIENT
    IS_SCEP_ENROLLMENT=false

    export AUTHENTICATOR_IN_USE
    export HTTP_CLIENT_IN_USE
    export IS_SCEP_ENROLLMENT

## Configure and build the Android client application
Follow the instructions below to configure and build the Android client application:

1. Download Android Studio version 3.4.1 or higher.
2. Get a Git clone of the project.
3. Download <a href="https://developer.android.com/sdk/index.html"> Android Studio bundle </a>.
4. Replace existing android.jar in <Android SDK Home>/platform/android-28/ with this: https://storage.googleapis.com/cdn-entgra/android-28/android.jar
5. Update your Android SDK with the following,
	-SDK Versions - 28
	-Build Tools Version - 28.0.3
	-Install/Update Android Support Library and Google Play Services
	-If you are on Windows platform, Install Google USB Driver
6. Open the client directory in the project with your Android Studio.
7. Clean and build.
8. Run the project on a device.
