# Football Calendar Sync

Sincronización automática de fixtures de fútbol con Google Calendar. Los partidos aparecen como eventos en tu calendario, se actualizan solos cuando se confirman equipos o resultados, y te llega un recordatorio 30 minutos antes.

**Actualmente soportado:** FIFA World Cup 2026

## ¿Cómo funciona?

1. Un script Python descarga el fixture desde [fixturedownload.com](https://fixturedownload.com)
2. Por cada partido, crea o actualiza el evento en un Google Calendar compartido
3. GitHub Actions corre el script automáticamente todos los días
4. Cuando la API actualiza equipos o resultados, el evento en el calendario se actualiza solo

## Estructura de un evento en el calendario

| Campo                | Ejemplo                                               |
| -------------------- | ----------------------------------------------------- |
| Título               | `Mundial 2026: Mexico vs South Africa`                |
| Título con resultado | `Mundial 2026: Argentina 2-1 France`                  |
| Descripción          | `Partido N° 1 — Fase de Grupos - Jornada 1 - Group A` |
| Ubicación            | `Mexico City Stadium`                                 |
| Duración             | 2h 30min (cubre tiempo extra eventual)                |
| Recordatorio         | 30 minutos antes                                      |

## Fases del torneo

| Ronda | Fase                       |
| ----- | -------------------------- |
| 1     | Fase de Grupos - Jornada 1 |
| 2     | Fase de Grupos - Jornada 2 |
| 3     | Fase de Grupos - Jornada 3 |
| 4     | Octavos de Final           |
| 5     | Cuartos de Final           |
| 6     | Semifinales                |
| 7     | Tercer Lugar               |
| 8     | Final                      |

## Roadmap

- [ ] Soporte para múltiples torneos desde un archivo de configuración
- [ ] Champions League
- [ ] Ligas nacionales (Premier, La Liga, etc.)
- [ ] Filtro por selección o equipo específico
