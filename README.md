# MIRA AI

Android companion app built with Jetpack Compose.

The GitHub Actions workflow builds `app-debug.apk` and uploads it as an artifact named
`MIRA-AI-debug-apk`. AI: Your World. Your Companion.
## Build on your phone (browser, desktop site on)
1. Create a GitHub repository.
2. Add file > Upload files: upload MiraAI.zip (do not unzip).
3. Add file > Create new file, name it `.github/workflows/android.yml`, paste the workflow from the ZIP, commit.
4. Actions > Build APK > wait for the green tick > download MIRA-AI-debug-apk, unzip, install.

## Use
Get an API key from your AI provider (Google AI Studio has had a free tier), paste it in Settings.
Commands: open camera, open browser, open youtube, set alarm 07:30, battery, device info,
wifi settings, bluetooth settings, search <words>, remember <fact>.

Privacy: chats and memories stay on the phone, but are sent to your AI provider when you chat. The key is stored in private app storage, not encrypted.
