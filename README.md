# Crónicas Imperiales — juego de cartas coleccionables para Android (Kotlin + Java)

Juego de cartas estilo "oro / aliados / castillo" con IA de 3 niveles, colección ilimitada y sobres infinitos. 100 % offline, sin permisos.

## Importante: contenido original
Este juego **no reproduce** el catálogo, nombres, textos ni ilustraciones de "Mitos y Leyendas" (son obra protegida). Replica el *género y la mecánica* con contenido propio:
5 ediciones originales de 80 cartas (400 cartas + Oro Básico), generadas por código con arte procedural. Si publicas en Play Store, no uses el nombre ni cartas reales del juego comercial.
Las cartas viven en `core/CardDB.java`; puedes reemplazar el generador por tu propio catálogo e imágenes (`CardRenderer.kt` dibuja el arte).

## Qué incluye
- **Menú**: Jugar vs IA, Colección, Abrir sobres, Cómo jugar.
- **Mazo inicial**: al primer inicio recibes 40 cartas al azar ya armadas.
- **Partida completa vs IA** (Fácil / Normal / Difícil): oro, aliados, armas, tótems, talismanes, ataque, bloqueo, castillo de 40 cartas.
- **Sobres**: una edición por sobre (5 ediciones), apertura **infinita**, animación de sacudida, rasgado y volteo carta a carta, efectos por rareza, resumen final. Tus cartas se guardan siempre.
- **Rarezas**: Normal 62 %, Poco común 25 %, Rara 9,5 %, Épica 3 %, Legendaria 0,5 % por carta; la última carta del sobre es Rara o mejor (80/17/3 %).
- **Colección** sin límite, con animación de portacartas que se abre, filtros por edición/rareza, páginas con deslizamiento. Cada carta se ve completa (coste, tipo, raza, Fuerza, texto, rareza, edición) y la **cantidad que posees en la esquina superior izquierda**. Tocar una carta la muestra en grande y permite añadirla/quitarla del mazo (máx. 3 copias; Oro Básico ilimitado).

## Reglas (propias)
- Castillo = mazo de 40. Pierde quien deba robar o recibir daño sin cartas.
- Turno: despiertas, robas 1 (el primero no roba en su 1.er turno), juegas 1 Oro + cartas pagadas con oro, atacas una vez, terminas.
- Aliados nuevos no atacan (salvo Ímpetu). Atacantes quedan cansados y no bloquean en el turno rival.
- Combate: gana la mayor Fuerza; empate = mueren ambos (Primer golpe gana empates). Sin bloqueo: daño al castillo = ceil(Fuerza/2) (+1 Asedio). Vuelo: solo lo bloquea otro Vuelo.

## Verificación hecha
El motor y la IA (`core/*.java`) están escritos en Java puro y **sí los compilé y simulé** (herramienta `tools/Sim.java`, 600 partidas por cruce):
Difícil gana 98 % a Fácil y 70 % a Normal; Normal gana 90 % a Fácil; ninguna partida queda sin terminar (media ≈ 17 turnos); 401 cartas con nombres únicos; frecuencias de rareza medidas en 550 000 cartas coherentes con las probabilidades.
Ejecutar: `java -m jdk.compiler/com.sun.tools.javac.Main -d out app/src/main/java/com/cronicas/imperiales/core/*.java tools/Sim.java && java -cp out Sim`
**La interfaz Kotlin (GameView, CardRenderer, Store) no pude compilarla ni probarla en pantalla** (sin Android SDK aquí). Revisé sintaxis y llamadas a la API, pero puede haber algún error menor de compilación o ajustes visuales: ábrelo en Android Studio y avísame con el mensaje.

## Ejecutar y publicar
1. Android Studio reciente (SDK 36) > Open > esta carpeta > Run ▶.
2. Cambia `applicationId` (`app/build.gradle.kts`) por el tuyo.
3. `Build > Generate Signed App Bundle` (AAB). Target SDK 36 ya configurado (requisito de Google Play).
4. Play Console: ícono 512 y gráfico 1024x500 en `store/`, textos en `store/listing.md`, política en `PRIVACY_POLICY.md`, y **mínimo 2 capturas** (tómalas tú). Datos recopilados: ninguno.
Ampliar: nueva edición = sube `CardDB.EDITIONS` y agrega nombre/razas; nuevas mecánicas = `Effect` + `Game.apply`. 
