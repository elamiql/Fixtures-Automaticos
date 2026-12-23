from google.oauth2.credentials import Credentials
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError

SCOPES = ['https://www.googleapis.com/auth/calendar']

CALENDAR_ID = '729b7cddf8da7ee8ab60b3a22b2260b5385767019ae8ef033d30856d383ee378@group.calendar.google.com'

creds = Credentials.from_authorized_user_file(
    'token.json',
    SCOPES
)

service = build(
    'calendar',
    'v3',
    credentials=creds
)

# Primero comprobamos que Google reconoce el calendario
try:
    calendario = service.calendars().get(
        calendarId=CALENDAR_ID
    ).execute()

    print("CALENDARIO ENCONTRADO")
    print("Nombre:", calendario['summary'])
    print("ID:", calendario['id'])
    print()

except HttpError as e:
    print("ERROR ACCEDIENDO AL CALENDARIO:")
    print(e)
    exit()


# Ahora intentamos crear UN SOLO evento
evento = {
    'summary': 'TEST - LaLiga',
    'description': 'Evento de prueba de la API',
    'start': {
        'dateTime': '2026-08-21T15:00:00Z',
        'timeZone': 'UTC',
    },
    'end': {
        'dateTime': '2026-08-21T17:00:00Z',
        'timeZone': 'UTC',
    },
}

try:
    resultado = service.events().insert(
        calendarId=CALENDAR_ID,
        body=evento
    ).execute()

    print("EVENTO CREADO CORRECTAMENTE")
    print("ID:", resultado['id'])
    print("Título:", resultado['summary'])

except HttpError as e:
    print("ERROR CREANDO EL EVENTO:")
    print(e)