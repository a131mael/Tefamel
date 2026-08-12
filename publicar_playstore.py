"""
Script de publicação automática na Google Play Store
Usa a Google Play Developer API v3

Requisitos:
  pip install google-auth google-auth-httplib2 google-api-python-client

Como usar:
  1. Coloca o ficheiro JSON do service account na mesma pasta (service_account.json)
  2. Coloca o AAB assinado na mesma pasta (app-release.aab)
  3. Executa: python3 publicar_playstore.py
"""

import sys
import json
from pathlib import Path

# Configuração
PACKAGE_NAME    = "br.com.tefamel.escolar"
SERVICE_ACCOUNT = "service_account.json"   # ficheiro JSON do service account
AAB_PATH        = "app-release.aab"        # ficheiro AAB assinado
TRACK           = "internal"               # "internal" | "alpha" | "beta" | "production"

def publicar():
    try:
        from google.oauth2 import service_account
        from googleapiclient.discovery import build
        from googleapiclient.http import MediaFileUpload
    except ImportError:
        print("ERRO: Instala as dependências:")
        print("  pip install google-auth google-auth-httplib2 google-api-python-client")
        sys.exit(1)

    if not Path(SERVICE_ACCOUNT).exists():
        print(f"ERRO: Ficheiro '{SERVICE_ACCOUNT}' não encontrado.")
        print("  Cria um service account na Play Console → Setup → API access")
        sys.exit(1)

    if not Path(AAB_PATH).exists():
        print(f"ERRO: Ficheiro '{AAB_PATH}' não encontrado.")
        print("  Gera o AAB: Android Studio → Build → Generate Signed Bundle")
        sys.exit(1)

    print(f"📦 Package: {PACKAGE_NAME}")
    print(f"📋 Track: {TRACK}")
    print(f"🔑 Service Account: {SERVICE_ACCOUNT}")
    print(f"📱 AAB: {AAB_PATH}")
    print()

    # Autenticação
    scopes = ["https://www.googleapis.com/auth/androidpublisher"]
    credentials = service_account.Credentials.from_service_account_file(
        SERVICE_ACCOUNT, scopes=scopes)
    service = build("androidpublisher", "v3", credentials=credentials)

    edits = service.edits()

    # 1. Criar edit
    print("1️⃣  Criando edit...")
    edit = edits.insert(packageName=PACKAGE_NAME).execute()
    edit_id = edit["id"]
    print(f"   Edit ID: {edit_id}")

    # 2. Upload do AAB
    print("2️⃣  Fazendo upload do AAB...")
    media = MediaFileUpload(AAB_PATH, mimetype="application/octet-stream")
    bundle = edits.bundles().upload(
        packageName=PACKAGE_NAME,
        editId=edit_id,
        media_body=media
    ).execute()
    version_code = bundle["versionCode"]
    print(f"   Version code: {version_code}")

    # 3. Assign to track
    print(f"3️⃣  Assignando ao track '{TRACK}'...")
    edits.tracks().update(
        packageName=PACKAGE_NAME,
        editId=edit_id,
        track=TRACK,
        body={"releases": [{"versionCodes": [str(version_code)], "status": "completed"}]}
    ).execute()

    # 4. Listing (descrição)
    print("4️⃣  Actualizando descrição...")
    listing = {
        "language": "pt-BR",
        "title": "Tefamel Escolar",
        "shortDescription": "Acompanhe a van escolar em tempo real. Localização, financeiro e contactos.",
        "fullDescription": """O Tefamel é o aplicativo oficial do transporte escolar Tefamel — Escolar e Turismo, de Palhoça, SC.

🗺️ PARA OS PAIS:
• Localização da van em tempo real no mapa
• Alertas de proximidade quando a van está chegando
• Financeiro: contratos, boletos e declaração de IR
• Contacto directo com o motorista via WhatsApp
• Dados do aluno e contactos de emergência

🚌 PARA MOTORISTAS E MONITORES:
• Rota completa por período (manhã, meio-dia, tarde)
• Lista de crianças com filtros por escola e turno
• Configuração de trocas entre carros
• Gestão de alunos no carro
• Mapa com localização de todas as escolas

Desenvolvido para simplificar a comunicação entre pais e motoristas no transporte escolar de Palhoça, SC."""
    }
    edits.listings().update(
        packageName=PACKAGE_NAME,
        editId=edit_id,
        language="pt-BR",
        body=listing
    ).execute()

    # 5. Commit
    print("5️⃣  Commitando alterações...")
    result = edits.commit(
        packageName=PACKAGE_NAME,
        editId=edit_id
    ).execute()
    print(f"✅ Publicado com sucesso!")
    print(f"   Track: {TRACK}")
    print(f"   Version Code: {version_code}")
    print()
    print("Acede à Play Console para ver o estado:")
    print("  https://play.google.com/console")

if __name__ == "__main__":
    publicar()
