# Kokonut_Hpbar

에고버스 전용 머리 위 체력바입니다(Paper 26.3 / Java 25). 플러그인 이름은 `kokonut_hpbar`이고 [BetterHealthBar](https://github.com/toxicity188/BetterHealthBar3)를 고쳐 씁니다. 원본 설명은 아래 "원본 README"에 그대로 두었습니다.

## 원본과 다른 점

- **26.3 전용**: 다른 버전의 NMS 모듈과 Skript, Parties, LevelledMobs, ModelEngine, Geyser·Floodgate 연동을 뺐습니다. BetterHud와 BetterModel 연동은 `Kokonut_HUD`와 `Kokonut_Model`에 맞췄습니다.
- **모양**: 체력바 틀과 10% 눈금, 갈무리9 이름, 이름 길이에 맞춰 늘어나는 반투명 배경판, 가운데 정렬한 효과 아이콘.
- **피해 잔상**: 맞으면 이전 체력에서 잠깐 멈췄다가 지금 체력까지 줄어듭니다(`util/HealthTrail`).
- **이름**: 바닐라 몹은 한국어 이름(`entity_names_ko.properties`)입니다. 플레이어는 칭호와 닉네임 두 줄이고 장착한 색을 입힙니다(`util/PlayerBarName`, Kokonut-Core 값).
- **높이**: 기본 0.6입니다(`config.yml` `default-height`). Kokonut_Model 모델이 있는 몹은 지금 자세의 모델 꼭대기에 맞춥니다(`compatibility/ModelTopAdapter`).
- **끄기 설정**: Kokonut_UI 설정에서 몹 체력바와 플레이어 체력바를 따로 끕니다. 끈 플레이어에게 달린 메타데이터 `kokonut_ui.health_bar_off`(몹)와 `kokonut_ui.player_health_bar_off`(플레이어)를 `HealthBarPlayerImpl`이 확인합니다.
- **다른 플러그인용**: 지금 체력바가 보이는 플레이어의 UUID 목록을 보는 사람의 메타데이터 `kokonut_hpbar.visible_player_bars`에 넣습니다.

## 리소스팩

- `plugins/Nexo/pack/external_packs/kokonut_hpbar`(`config.yml` `build-folder`)에 만들고 Nexo가 합쳐서 배포합니다.
- 팩은 늘 같은 순서와 시각으로 만듭니다. 서버마다 파일이 다르면 서버를 옮길 때 팩을 다시 받게 되므로, 팩을 만드는 코드를 고칠 때 이 순서를 지켜야 합니다.
- 체력바 모양은 `dist/src/main/resources/default/`의 `healthbars`·`layouts`·`images`·`texts`에 있습니다.

## 빌드

`core` 폴더에서 실행합니다. 결과는 `core/plugin/`에 모입니다.

```powershell
.\gradlew.bat buildHpbar -x deployPlugins
```

---

# 원본 README

아래는 원본 BetterHealthBar의 설명입니다. 지원 버전과 연동 목록은 이 포크와 다릅니다.

<div align="center">  
  
![healthbar](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/8af7d97c-3277-42f7-bccd-d5e124dfa5df)  

**NOTICE: If you want to use BetterHealthBar with shaderspack, set use-core-shaders to false in config.yml (Default is true)**  

Welcome to BetterHealthBar!

[![GitHub Release](https://img.shields.io/github/v/release/toxicity188/BetterHealthBar3?display_name=release&style=for-the-badge&logo=kotlin)](https://github.com/toxicity188/BetterHealthBar3/releases/latest)
[![Discord](https://img.shields.io/badge/Discord-%235865F2.svg?style=for-the-badge&logo=discord&logoColor=white)](https://discord.com/invite/rePyFESDbk) 
[![GitHub Issues or Pull Requests](https://img.shields.io/github/issues/toxicity188/BetterHealthBar3?style=for-the-badge&logo=github)](https://github.com/toxicity188/BetterHealthBar3/issues) 
[![bStats Servers](https://img.shields.io/bstats/servers/21802?style=for-the-badge&logo=minecraft&label=bStats&color=0%2C150%2C136%2C0)](https://bstats.org/plugin/bukkit/BetterHealthBar/21802)
[![Static Badge](https://img.shields.io/badge/paypal-toxicity-blue?style=for-the-badge&logo=paypal)](https://www.paypal.com/paypalme/toxicity188?country.x=KR&locale.x=en_US)

</div>

![156ab45b912cc836](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/b6a9871b-0e96-48d1-84c5-7dd491576c4b)  

### Asynchronous health bar creation
![327962748-ae033d45-f040-486e-9943-6ce9c1cf6bc6](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/64a96e7a-04ac-4ae2-b9e0-9b71a62de04b)  
This plugin implements beautiful health bar!

### Sight trace
![ezgif-4-6688863fff](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/8484a92e-d0c2-4fd5-a766-5c5cb9fe697c)  
This plugin supports sight-trace system.

### Custom core shaders
![2024_05_03_10_05_19_637-min](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/7a0efa03-a6e7-42fd-b38e-a92d69503ad3)  
This plugin has it's own core shaders, fixes z-fighting issue!

### Stack system
![녹화_2024_05_05_10_11_17_395-min](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/d0903a79-e55d-4634-babb-063af2ef0c7c)  
This plugin supports stack system, make it supports many system like buff.

### ModelEngine support
![2024-05-05_08 58 58](https://github.com/toxicity188/BetterHealthBar3/assets/114675706/4d87bab8-a3d9-4df6-957c-d04c8f490282)  
This plugin supports ModelEngine, automatically detects mob's height.

# Dependency
No

# Version
1.19.4-1.21.4

# Command
/healthbar - Reload command

# Permission
betterhealthbar.reload - Access to reload command

# Build
./gradlew build

# API
[![](https://jitpack.io/v/toxicity188/BetterHealthBar3.svg)](https://jitpack.io/#toxicity188/BetterHealthBar3)
``` kotlin
repositories {
  mavenCenteral()
  maven("https://jitpack.io")
}

dependencies {
  compileOnly("com.github.toxicity188:BetterHealthBar3:VERSION"}
}
```
# License
This plugin is basically premium plugin, so you have to purchase it in SpigotMC to use it. but i allow you to download source, decompile/compile plugin or rebuild.

# Extra
![화면 캡처 2024-12-03 003808](https://github.com/user-attachments/assets/44f6a200-96e0-45f4-8af2-0358eb11001d)  
In short, I never do it myself; why don't you request MythicCraft to make a MythicHealthBar too?
