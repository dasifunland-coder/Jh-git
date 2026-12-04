# 게임 아트 리소스 추출기

Unity·Unreal 게임 클라이언트를 등록하면 그 안의 텍스처, 스프라이트, 오디오(효과음·BGM), 3D 모델, 애니메이션, 이펙트·머티리얼 설정, Spine·Live2D 2D 애니메이션, 폰트, 영상을 추출해 주는 데스크톱 앱입니다.

> **사용 전 안내**
> - 본인이 정당하게 보유한 게임을 개인 학습·분석·모딩 목적으로 살펴볼 때만 쓰세요. 추출한 리소스의 저작권은 각 게임사에 있습니다. **재배포하거나 다른 프로젝트에 쓰면 저작권 침해**입니다.
> - **암호화된 리소스는 풀지 않고 건너뜁니다.** 암호화를 우회하는 기능은 없습니다.
> - 게임 파일은 읽기만 하고 수정하지 않습니다. 온라인 게임은 게임을 끈 상태에서 쓰세요.

## 사용법

1. `GameAssetExtractor-Setup-x.y.z.exe`로 설치하고 시작 메뉴에서 실행합니다. 관리자 권한 없이 현재 사용자에게 설치되며, 설치 없이 쓰려면 Portable zip을 풀고 `GameAssetExtractor.exe`를 실행하세요. (Windows 10 이상, 64비트)
2. **폴더 등록**(게임 설치 폴더) 또는 **파일 등록**(APK, XAPK, IPA, ZIP, .pak 등)을 누릅니다. 창에 끌어다 놓아도 됩니다.
3. 엔진과 버전이 자동으로 판별됩니다.
4. 추출할 종류와 저장 폴더를 고르고 **추출 시작**을 누릅니다.
5. **결과 보기** 탭에서 썸네일로 확인하거나, **결과 폴더 열기**로 폴더를 엽니다.

결과는 `저장 폴더/게임 이름/텍스처|스프라이트|오디오|3D모델|애니메이션|머티리얼|이펙트|폰트|영상|원본파일/…`로 정리되고, 게임 안의 폴더 구조를 따라갑니다.

## 지원 범위

| | Unity | Unreal (UE4.0 ~ UE5.x) |
|---|---|---|
| 입력 | 설치 폴더, APK/XAPK/IPA/ZIP, AssetBundle, WebGL 빌드 | 설치 폴더, .pak, IoStore(.utoc/.ucas), 루즈 .uasset |
| 텍스처 | PNG | PNG |
| 스프라이트 | PNG (아틀라스에서 잘라냄) | 텍스처에 포함 |
| 오디오 | WAV 등 (FMOD 디코딩) | WAV/OGG 등 |
| 3D 모델 | OBJ | glTF 2.0 또는 ActorX(.psk) |
| 애니메이션 | AnimationClip·Animator·Avatar 설정값 JSON (키프레임 포함) | 애니메이션 시퀀스 → ActorX(.psa), 몽타주·블렌드스페이스·스켈레톤 → JSON |
| 머티리얼 | 설정값 JSON + 연결된 텍스처·셰이더 이름 | 머티리얼·머티리얼 인스턴스 설정값 JSON (텍스처 경로 포함) |
| Spine · Live2D | `.skel`·`.atlas`·Spine JSON(아틀라스 페이지 텍스처를 같은 폴더에 함께 저장), `.moc3`·`model3/motion3/physics3.json` | 패키지 밖 일반 파일로 들어 있는 `.skel`·`.atlas`·`.moc3` |
| 이펙트 | ParticleSystem·VFX Graph·Trail·Line 설정값 JSON + 연결된 머티리얼·메시 이름 | Niagara·Cascade 파티클 시스템 설정값 JSON |
| 폰트·영상 | TTF/OTF, MP4 등 | 원본 파일로 복사 (ufont, bk2 등) |
| 원본 파일 | png, ogg, mp4 등 이미 일반 포맷인 파일 | png, bk2, wem, bnk 등 |

### 이어서 받기 · 중복 제거

- **이어서 받기 (기본 켜짐)**: 결과 폴더의 `.asset_manifest.json`에 무엇을 어디에 저장했는지 기록합니다. 다시 추출하면 이미 받은 리소스는 건너뛰므로, 중간에 멈췄거나 게임이 업데이트됐을 때 새로 생긴 것만 받습니다. 끄면 처음부터 다시 추출하고, 같은 이름의 파일은 덮어씁니다.
- **중복 파일 제거 (기본 켜짐)**: 여러 번들이나 pak에 같은 리소스가 들어 있으면 내용이 같은 파일을 한 번만 저장합니다. 같은 종류 안에서만 비교하고, 서로 이름으로 참조하는 Spine·Live2D 파일은 세트가 깨지지 않도록 제외합니다.

### 번들이 서로 참조하는 Unity 게임

모바일 게임(특히 Addressables를 쓰는 게임)은 리소스를 여러 번들로 나누고, 한 번들의 스프라이트가 다른 번들의 텍스처를 가리키곤 합니다. 추출을 시작하면 모든 번들의 머리말만 빠르게 읽어 "어느 번들에 무엇이 있는지" 색인을 만들고, 다른 번들을 참조하는 리소스를 만나면 그 번들을 찾아 연결합니다. 그래서 번들을 하나씩 따로 열 때 빠지던 스프라이트·머티리얼 텍스처도 추출됩니다.

### 이펙트·애니메이션에 대해

- **이펙트는 그대로 재생할 수 있는 형식으로 바꿀 수 없습니다.** 파티클은 엔진 전용 시뮬레이션 설정이라, 설정값(JSON)과 거기에 쓰인 텍스처·메시·머티리얼을 꺼내는 데까지 가능합니다. 쓰인 텍스처와 메시는 `텍스처`, `3D모델` 폴더에 같은 경로로 함께 추출됩니다.
- **Unity 애니메이션**은 Blender 등에서 바로 쓰는 파일로 바꿔 주는 도구가 없어서 키프레임 데이터(JSON)로 꺼냅니다.
- **Unreal 애니메이션(.psa)**은 Blender의 PSK/PSA 애드온으로 불러올 수 있습니다. 같은 스켈레톤의 메시를 .psk로 함께 받으려면 *3D 모델 형식*을 ActorX로 고르세요.
- 셰이더는 컴파일된 상태라 원본을 복원할 수 없어 이름만 기록합니다.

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
│  ├─ unity_index.py    Unity 번들 간 참조 색인
│  ├─ manifest.py       이어서 받기·중복 제거 기록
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

Windows 설치 파일은 GitHub Actions(`Asset Extractor build`)가 만듭니다. 작업 브랜치에 `asset-extractor` 변경을 push하거나 Actions 탭에서 수동으로 실행하면 돌고, Actions 사용 시간을 씁니다. 결과는 실행 기록의 아티팩트로 올라갑니다.

- `GameAssetExtractor-Setup-x.y.z` — 설치 프로그램(Inno Setup). 시작 메뉴·바탕화면 바로가기, 제어판에서 제거 가능
- `GameAssetExtractor-Portable-x.y.z` — 설치 없이 쓰는 zip

직접 만들려면 Windows에서 `python build.py` 후 `iscc installer\GameAssetExtractor.iss`를 실행합니다([Inno Setup 6](https://jrsoftware.org/isinfo.php) 필요). 제거해도 등록한 게임 목록(`%APPDATA%\GameAssetExtractor`)과 추출 결과는 남습니다.

## 오픈소스 라이선스

배포본에는 `THIRD_PARTY_NOTICES.txt`(사용한 모든 Python·.NET 패키지의 라이선스)와 `licenses/` 폴더(표준 라이선스 전문)가 들어 있고, 앱의 사이드바 **라이선스** 버튼으로도 볼 수 있습니다. `build.py`가 실제로 묶이는 패키지를 기준으로 빌드할 때마다 새로 만듭니다(`python tools/collect_licenses.py`로 직접 만들 수도 있습니다).

- Qt·PySide6는 LGPL-3.0입니다. 배포본에서 별도 파일로 동적 링크되어 있어 사용자가 교체할 수 있습니다.
- **FMOD**: Unity 오디오 디코딩에 쓰는 FMOD 라이브러리는 오픈소스가 아니며 FMOD 자체 라이선스(https://www.fmod.com/legal)를 따릅니다. 배포본을 다른 사람에게 나눠 주기 전에 조건을 확인하세요.

## 사용한 오픈소스

- [UnityPy](https://github.com/K0lb3/UnityPy) (MIT)
- [CUE4Parse](https://github.com/FabianFG/CUE4Parse) (Apache-2.0)
- [PySide6 / Qt](https://www.qt.io/qt-for-python) (LGPL-3.0)
