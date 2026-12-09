# SecureVault

Empieza por [vault/CLAUDE.md](vault/CLAUDE.md). Para los requisitos académicos, consulta el [manifiesto del original](vault/archivo/MANIFIESTO.md) y sus páginas citadas en la [matriz](vault/dominio/requisitos-y-tacticas.md).

Aplica [ub-mode](vault/CLAUDE.md#trabajo) en el orden **First Make it Work → Then Make it Right → Follow Practice**. La skill instalada se identifica como `ub-mode` en el catálogo local del agente.

Sigue [**Secure by Design**](https://www.manning.com/books/secure-by-design), de Dan Bergh Johnsson, Daniel Deogun y Daniel Sawano. Modela políticas con primitivas de dominio, valida en las fronteras, comprueba autorización por operación y reduce la exposición de secretos y privilegios.

**Todo Java de producción deriva de documentación y de una prueba unitaria previamente escrita y ejecutada en rojo por el motivo esperado.** Cita el RF/RNF y CU aplicables. Después implementa el mínimo que lleve la prueba a verde, refactoriza con la suite verde y anota ambas ejecuciones en la bóveda. En fase 1 el alcance es documentación, trazabilidad, herramientas y preparación TDD.
