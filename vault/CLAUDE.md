# SecureVault · Bóveda de trabajo

La bóveda es la fuente de verdad del proyecto. El PDF archivado tiene prioridad para los requisitos académicos.

## Inicio

1. Identifica a la persona en `AUTORES.md` y confirma su clave en `.autor`.
2. Desde la raíz del repositorio ejecuta `python3 vault/herramientas/ver.py inicio`.
3. Ejecuta `python3 vault/herramientas/verificar.py`. Si el mapa difiere, revisa el cambio del sistema y regenera con `python3 vault/herramientas/mapa_java.py`.
4. Consulta requisitos, contratos y el registro aplicable antes de cambiar el sistema.

## Trabajo

- Sigue `AGENTS.md` en la raíz. Documentación → prueba unitaria roja por la razón esperada → cambio mínimo verde → refactor con pruebas verdes.
- Documenta el alcance de cada verificación y conserva un solo lugar por dato. Cita notas con enlaces wiki y registros por ID.
- Crea decisiones, preguntas y tareas con `nuevo.py`. Una propuesta solo pasa a decidida con confirmación humana registrada.
- Actualiza el estado cuando cambie el sistema real. Usa una ficha de arquitectura por módulo y regenera el inventario desde el código y SQL.
- Registra cambios y motivos en tu bitácora del día. Cada persona edita sus registros y su bitácora.
- Conserva intactos los originales de `archivo/` y su huella en el manifiesto. Las notas generadas se actualizan con su herramienta.
- Requiere solicitud para crear nuevas notas de referencia. Mantén secretos, llaves privadas y datos personales fuera del vault y del repositorio.

## Cierre de sesión

1. Regenera el mapa si cambian Maven, Java o SQL.
2. Usa `nuevo.py bitacora` y deja evidencias y pendientes. Máximo 40 líneas por día y autor.
3. Ejecuta `verificar.py` hasta obtener `OK` y registra el estado de Maven.
4. Guarda y deja constancia de cuándo sincronizar. Un commit o push requiere autorización.

| Busco | Consulto |
|---|---|
| Estado de fase y realidad del sistema | [[ESTADO]] y [[sistemas]] |
| Especificación del profesor | [[MANIFIESTO]] |
| Requisitos y pruebas previstas | [[requisitos-y-tacticas]] |
| Primitivas y formato de red | [[modelo-dominio-y-contratos]] |
| Inventario y valores efectivos | [[mapa-sistema]] y [[valores]] |
| Decisiones, preguntas y tareas | [[REGISTRO]], [[PREGUNTAS]] y [[TAREAS]] |
| Uso de herramientas | [[LEEME]] |
