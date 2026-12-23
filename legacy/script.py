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

SCOPES = ['https://www.googleapis.com/auth/calendar']

FIXTURES = [
    {
        'url': 'https://fixturedownload.com/feed/json/la-liga-2026/fc-barcelona',
        'calendar_id': '729b7cddf8da7ee8ab60b3a22b2260b5385767019ae8ef033d30856d383ee378@group.calendar.google.com',
        'prefix': 'laliga',
        'liga': 'LaLiga',
    },
    {
        'url': 'https://fixturedownload.com/feed/json/champions-league-2026/barcelona',
        'calendar_id': '729b7cddf8da7ee8ab60b3a22b2260b5385767019ae8ef033d30856d383ee378@group.calendar.google.com',  # mismo calendario, mismo equipo
        'prefix': 'ucl',
        'liga': 'Champions League',
    },
]

def elegir_fixtures():
    print("\n¿Qué querís sincronizar?")
    print("0. Todos")
    for i, fixture in enumerate(FIXTURES, start=1):
        print(f"{i}. {fixture['liga']}")

    opcion = input("\nElegí una opción: ").strip()

    if opcion == "0":
        return FIXTURES

    try:
        idx = int(opcion) - 1
        if 0 <= idx < len(FIXTURES):
            return [FIXTURES[idx]]
        else:
            print("Opción inválida, sincronizando todos por defecto.")
            return FIXTURES
    except ValueError:
        print("Opción inválida, sincronizando todos por defecto.")
        return FIXTURES

def sincronizar_fixture(service, fixture, tiempo_espera):
    print(f"Descargando el fixture de {fixture['liga']}...")
    try:
        response = requests.get(fixture['url'])
        response.raise_for_status()
        partidos = response.json()
    except requests.exceptions.RequestException as e:
        print(f"Error al descargar los datos de {fixture['liga']}: {e}")
        return

    print(f"Se encontraron {len(partidos)} partidos de {fixture['liga']} listos para procesar.\n")

    for partido in tqdm(partidos, desc=f"Sincronizando {fixture['liga']}", unit="partido", ncols=80):
        local = partido.get('HomeTeam', 'Por definir')
        visita = partido.get('AwayTeam', 'Por definir')
        if local in ["To be announced", "", None]: local = "Por definir"
        if visita in ["To be announced", "", None]: visita = "Por definir"

        score_home = partido.get('HomeTeamScore')
        score_away = partido.get('AwayTeamScore')
        if score_home is not None and score_away is not None:
            resumen = f"{fixture['liga']} 2026: {local} {score_home}-{score_away} {visita}"
        else:
            resumen = f"{fixture['liga']} 2026: {local} vs {visita}"

        descripcion = f"Jornada N° {partido.get('RoundNumber')}"

        start_time_str = partido.get('DateUtc')
        if not start_time_str:
            tqdm.write(f"Saltando partido sin fecha: {resumen}")
            continue

        start_dt = datetime.strptime(start_time_str, "%Y-%m-%d %H:%M:%SZ")
        end_dt = start_dt + timedelta(hours=2, minutes=30)

        evento_id = f"{fixture['prefix']}{partido.get('MatchNumber')}"

        event = {
            'id': evento_id,
            'summary': resumen,
            'location': partido.get('Location', 'Estadio por definir'),
            'description': descripcion,
            'start': {'dateTime': start_dt.isoformat() + 'Z', 'timeZone': 'UTC'},
            'end': {'dateTime': end_dt.isoformat() + 'Z', 'timeZone': 'UTC'},
            'reminders': {'useDefault': False, 'overrides': [{'method': 'popup', 'minutes': 30}]},
        }

        try:
            service.events().insert(calendarId=fixture['calendar_id'], body=event).execute()
        except HttpError as e:
            if e.resp.status == 409:
                try:
                    service.events().update(calendarId=fixture['calendar_id'], eventId=evento_id, body=event).execute()
                except Exception as update_err:
                    tqdm.write(f"Error al actualizar {resumen}: {update_err}")
            else:
                tqdm.write(f"Error en la API con {resumen}: {e}")
        except Exception as e:
            tqdm.write(f"Error critico con {resumen}: {e}")

        time.sleep(tiempo_espera)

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

    if is_github:
        fixtures_a_sincronizar = FIXTURES  # en Actions no hay input(), corre todos
    else:
        fixtures_a_sincronizar = elegir_fixtures()

    for fixture in fixtures_a_sincronizar:
        sincronizar_fixture(service, fixture, tiempo_espera)

    print("\nProceso finalizado. Calendario sincronizado con la API.")


if __name__ == '__main__':
    main()