import os
import os.path
import requests
import time
from datetime import datetime, timedelta
from google.auth.transport.requests import Request
from google.oauth2.credentials import Credentials
from google_auth_oauthlib.flow import InstalledAppFlow
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from tqdm import tqdm

SCOPES = ['https://www.googleapis.com/auth/calendar.events']
API_URL = 'https://fixturedownload.com/feed/json/fifa-world-cup-2026'
CALENDAR_ID = 'd468d87b5292567301761ea5ae84c247f70d0ae9970e509e19f3951a7b0888da@group.calendar.google.com'

FASES = {
    1: "Fase de Grupos - Jornada 1",
    2: "Fase de Grupos - Jornada 2",
    3: "Fase de Grupos - Jornada 3",
    4: "Octavos de Final",
    5: "Cuartos de Final",
    6: "Semifinales",
    7: "Tercer Lugar",
    8: "Final",
}


def main():
    creds = None
    if os.path.exists('token.json'):
        try:
            creds = Credentials.from_authorized_user_file('token.json', SCOPES)
        except Exception:
            creds = None

    if not creds or not creds.valid:
        if creds and creds.expired and creds.refresh_token:
            creds.refresh(Request())
        else:
            flow = InstalledAppFlow.from_client_secrets_file('credentials.json', SCOPES)
            creds = flow.run_local_server(port=0)
        with open('token.json', 'w') as token:
            token.write(creds.to_json())

    service = build('calendar', 'v3', credentials=creds)

    is_github = os.environ.get('GITHUB_ACTIONS') == 'true'
    tiempo_espera = 0.5 if is_github else 0.1

    print("Descargando el fixture en vivo desde la API...")
    try:
        response = requests.get(API_URL)
        response.raise_for_status()
        partidos = response.json()
    except requests.exceptions.RequestException as e:
        print(f"Error al descargar los datos: {e}")
        return

    print(f"Se encontraron {len(partidos)} partidos listos para procesar.\n")

    for partido in tqdm(partidos, desc="Sincronizando", unit="partido", ncols=80):

        local = partido.get('HomeTeam', 'Por definir')
        visita = partido.get('AwayTeam', 'Por definir')
        round_num = partido.get('RoundNumber')
        grupo = partido.get('Group')
        fase = FASES.get(round_num, f"Ronda {round_num}")

        if local in ["To be announced", "", None]: local = "Por definir"
        if visita in ["To be announced", "", None]: visita = "Por definir"

        # Incluir marcador en el resumen si el partido ya se jugó
        score_home = partido.get('HomeTeamScore')
        score_away = partido.get('AwayTeamScore')
        if score_home is not None and score_away is not None:
            resumen = f"Mundial 2026: {local} {score_home}-{score_away} {visita}"
        else:
            resumen = f"Mundial 2026: {local} vs {visita}"

        descripcion_grupo = f" - {grupo}" if grupo else ""
        descripcion = f"Partido N° {partido.get('MatchNumber')} - {fase}{descripcion_grupo}"

        start_time_str = partido.get('DateUtc')
        if not start_time_str:
            tqdm.write(f"Saltando partido sin fecha: {resumen}")
            continue

        start_dt = datetime.strptime(start_time_str, "%Y-%m-%d %H:%M:%SZ")
        end_dt = start_dt + timedelta(hours=2, minutes=30)

        start_formatted = start_dt.isoformat() + 'Z'
        end_formatted = end_dt.isoformat() + 'Z'

        match_number = partido.get('MatchNumber')
        evento_id = f"mundial2026match{match_number}"

        event = {
            'id': evento_id,
            'summary': resumen,
            'location': partido.get('Location', 'Estadio por definir'),
            'description': descripcion,
            'start': {
                'dateTime': start_formatted,
                'timeZone': 'UTC',
            },
            'end': {
                'dateTime': end_formatted,
                'timeZone': 'UTC',
            },
            'reminders': {
                'useDefault': False,
                'overrides': [
                    {'method': 'popup', 'minutes': 30},
                ],
            },
        }

        try:
            service.events().insert(calendarId=CALENDAR_ID, body=event).execute()
        except HttpError as e:
            if e.resp.status == 409:
                try:
                    service.events().update(calendarId=CALENDAR_ID, eventId=evento_id, body=event).execute()
                except Exception as update_err:
                    tqdm.write(f"Error al actualizar {resumen}: {update_err}")
            else:
                tqdm.write(f"Error en la API con {resumen}: {e}")
        except Exception as e:
            tqdm.write(f"Error critico con {resumen}: {e}")

        time.sleep(tiempo_espera)

    print("\nProceso finalizado. Calendario sincronizado con la API.")


if __name__ == '__main__':
    main()