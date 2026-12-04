# 게임 아트 리소스 추출기

Unity·Unreal 게임 클라이언트를 등록하면 그 안의 텍스처, 스프라이트, 오디오, 3D 모델, 폰트, 영상을 추출해 주는 데스크톱 앱입니다.

> **사용 전 안내**
> - 본인이 정당하게 보유한 게임을 개인 학습·분석·모딩 목적으로 살펴볼 때만 쓰세요. 추출한 리소스의 저작권은 각 게임사에 있습니다. **재배포하거나 다른 프로젝트에 쓰면 저작권 침해**입니다.
> - **암호화된 리소스는 풀지 않고 건너뜁니다.** 암호화를 우회하는 기능은 없습니다.
> - 게임 파일은 읽기만 하고 수정하지 않습니다. 온라인 게임은 게임을 끈 상태에서 쓰세요.

## 사용법

1. `GameAssetExtractor.exe`를 실행합니다.
2. **폴더 등록**(게임 설치 폴더) 또는 **파일 등록**(APK, XAPK, IPA, ZIP, .pak 등)을 누릅니다. 창에 끌어다 놓아도 됩니다.
3. 엔진과 버전이 자동으로 판별됩니다.
4. 추출할 종류와 저장 폴더를 고르고 **추출 시작**을 누릅니다.
5. **결과 보기** 탭에서 썸네일로 확인하거나, **결과 폴더 열기**로 폴더를 엽니다.

결과는 `저장 폴더/게임 이름/텍스처|스프라이트|오디오|3D모델|폰트|영상|원본파일/…`로 정리되고, 게임 안의 폴더 구조를 따라갑니다.

## 지원 범위

| | Unity | Unreal (UE4.0 ~ UE5.x) |
|---|---|---|
| 입력 | 설치 폴더, APK/XAPK/IPA/ZIP, AssetBundle, WebGL 빌드 | 설치 폴더, .pak, IoStore(.utoc/.ucas), 루즈 .uasset |
| 텍스처 | PNG | PNG |
| 스프라이트 | PNG (아틀라스에서 잘라냄) | 텍스처에 포함 |
| 오디오 | WAV 등 (FMOD 디코딩) | WAV/OGG 등 |
| 3D 모델 | OBJ | glTF 2.0 또는 ActorX(.psk) |
| 폰트·영상 | TTF/OTF, MP4 등 | 원본 파일로 복사 (ufont, bk2 등) |
| 원본 파일 | png, ogg, mp4 등 이미 일반 포맷인 파일 | png, bk2, wem, bnk 등 |

### 추출이 안 되거나 일부만 되는 경우

- **암호화된 게임**: Unreal의 AES 암호화 pak, UnityCN이나 자체 암호화를 쓴 번들은 건너뜁니다. 로그에 "암호화되어 건너뜀"으로 표시됩니다.
- **Unreal 엔진 버전**: 실행 파일에서 버전을 찾지 못하면 최신 버전으로 시도합니다. 실패가 많으면 *Unreal 옵션 → 엔진 버전*에서 직접 고르세요. 게임사가 엔진을 개조한 경우에는 실패할 수 있습니다.
- **UE5 게임의 매핑 파일(.usmap)**: 많은 UE5 게임은 이 파일이 있어야 텍스처를 읽을 수 있습니다. 게임 폴더에 .usmap 파일이 있으면 자동으로 쓰고, 없으면 직접 지정해야 합니다.
- **Oodle 압축**: 게임 폴더에 `oo2core_*.dll`이 있으면 자동으로 씁니다. 엔진에 Oodle이 포함되어 dll이 없는 게임은 *Oodle 파일* 칸에 직접 지정하세요. 이 앱은 외부에서 DLL을 자동으로 내려받지 않습니다.
- **Wwise 오디오(.wem/.bnk)**: 원본 그대로 복사합니다. 재생하려면 vgmstream 같은 별도 도구를 쓰세요.
- **자체 엔진 게임**: 지원하지 않습니다.

## 구조

```
asset-extractor/
├─ run.py               진입점 (GUI / --unity-worker)
├─ app/
│  ├─ gui.py            PySide6 GUI
│  ├─ detect.py         엔진·버전 판별
│  ├─ unity_worker.py   Unity 추출 (UnityPy)
│  ├─ runner.py         워커 실행 명령 구성
│  ├─ registry.py       등록 목록·설정 저장 (%APPDATA%/GameAssetExtractor)
│  └─ protocol.py       워커 ↔ GUI JSON Lines 메시지
├─ ue_helper/           Unreal 추출 헬퍼 (C#, CUE4Parse)
├─ tests/
└─ build.py             배포본 빌드
```

추출은 별도 프로세스에서 돌기 때문에 문제가 생겨도 GUI가 멈추지 않고 취소할 수 있습니다. Unity 추출은 Python(UnityPy)이, Unreal 추출은 .NET 헬퍼(CUE4Parse)가 맡습니다. 둘 다 같은 JSON Lines 형식으로 진행 상황을 GUI에 보냅니다.

## 개발 환경에서 실행

필요한 것: Python 3.11 이상, .NET 10 SDK(Unreal 추출을 쓸 때만)

```bash
cd asset-extractor
pip install -r requirements.txt
dotnet build ue_helper -c Release     # Unreal 헬퍼
python run.py
```

테스트:

```bash
pip install pytest cryptography
python -m pytest tests
```

## 배포본 빌드

```bash
pip install pyinstaller
python build.py        # dist/GameAssetExtractor 폴더 생성 (현재 OS용)
```

GitHub에서는 **Actions → Asset Extractor build → Run workflow**를 누르면 Windows 배포본이 아티팩트(zip)로 올라갑니다. 이 워크플로는 수동으로 실행할 때만 돌고, Actions 사용 시간을 씁니다.

## 사용한 오픈소스

- [UnityPy](https://github.com/K0lb3/UnityPy) (MIT)
- [CUE4Parse](https://github.com/FabianFG/CUE4Parse) (Apache-2.0)
- [PySide6 / Qt](https://www.qt.io/qt-for-python) (LGPL-3.0)
