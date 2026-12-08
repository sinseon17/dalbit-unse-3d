# 그린케어 입찰 관리 — 안드로이드 앱

`https://sinseon17.github.io/dalbit-unse-3d/greencare-bid/` 웹 앱을 감싼 안드로이드 앱(WebView).
패키지 `com.greencare.bid`, 앱 이름 **그린케어 입찰**.

## 쓰는 법

- 앱을 열면 항상 웹에서 화면(HTML)을 새로 받는다. **매일 08:30 웹 페이지만 갱신하면 앱은 그대로 두어도 새 공고가 보인다.**
- 아래로 당기면 새로고침. 다른 앱에 다녀와 10분이 지났으면 자동으로 새로 받는다.
- 인터넷이 없으면 앱에 넣어 둔 저장 화면(`app/src/main/assets/offline/`)을 보여 준다.
- 입찰 메모는 웹 페이지의 localStorage에 남아 앱을 껐다 켜도 유지된다.
- 나라장터·코리아비드·전화·메일 링크는 안드로이드 기본 앱으로 넘어간다.

## 빌드

GitHub Actions `.github/workflows/greencare-apk.yml` (수동 실행) 에서 만든다.
저장소 Secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.

로컬에서 빌드하려면 JDK 17 + Android SDK(Build-Tools 36.0.0, Platform 36) 가 필요하다.

```bash
cd android-app
./gradlew assembleRelease
```

## 오프라인 저장 화면 갱신

웹 페이지가 크게 바뀌면 `app/src/main/assets/offline/` 의 `index.html`·`manifest.json`·`icons/` 를
`greencare-bid/` 폴더 내용으로 다시 복사해 두면 된다(앱을 다시 빌드할 때만 필요).

## CI 워크플로 파일

`android-app/ci/greencare-apk.yml` 은 GitHub Actions 빌드 정의입니다.
Pickle의 GitHub 연결에 워크플로 쓰기 권한이 없어 `.github/workflows/` 로 바로 올리지 못했으므로,
사용자가 앱의 GitHub 연결 설정에서 Actions 권한을 켠 뒤 `.github/workflows/greencare-apk.yml` 로 옮기면
Actions 탭에서 수동 실행(Build GreenCare Bid APK)으로 APK를 만들 수 있습니다.
