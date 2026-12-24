# Atualização automática: criar a chave (quando puder)

Sem a chave o app compila normal, só não se atualiza sozinho.
O repositório precisa ser **público**.

## 1. No celular, instale o Termux (pela F-Droid) e rode um comando por vez

    pkg install openjdk-17
    keytool -genkeypair -keystore panda.jks -alias panda -keyalg RSA -keysize 2048 -validity 10000

Ele pede uma senha (6 ou mais caracteres) e alguns dados; no final responda `yes`.

    base64 -w0 panda.jks > panda.txt
    termux-setup-storage
    cp panda.jks panda.txt ~/storage/downloads/

## 2. No GitHub: Settings > Secrets and variables > Actions > New repository secret

- `KEYSTORE_BASE64`: todo o texto de panda.txt
- `KEYSTORE_PASSWORD`: a senha que você criou

## 3. Publicar

Aba Actions > "Build APKs (celular e TV)" > Run workflow.
Baixe o APK em Releases. Na primeira vez, faça backup, desinstale o Panda antigo e instale este.

## Cuidados

- Guarde panda.jks e a senha em lugar seguro. Perdeu, perdeu a atualização.
- Nunca envie panda.jks ou panda.txt para o repositório.
- Depois apague panda.txt.
- Se o upload pelo celular ignorar a pasta `.github`, edite `.github/workflows/build-apks.yml` direto no site e cole o conteúdo novo.
