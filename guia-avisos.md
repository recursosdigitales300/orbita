# Activar las notificaciones de Órbita

Se hace una sola vez, desde la computadora. Son 2 pasos en Supabase y 1 en cada celu.
**No hace falta copiar ni pegar ninguna clave.**

## 1. Crear la función

1. Entrá a https://supabase.com/dashboard y abrí el proyecto **orbita**.
2. En el menú de la izquierda, tocá **Edge Functions**.
3. Tocá **Deploy a new function** y elegí **Via Editor**.
4. En el nombre poné exactamente `avisos` (en minúscula).
5. Borrá todo el código de ejemplo. Abrí `D:\mi-ciclo\supabase\2-funcion-avisos.ts` con el Bloc de notas, copiá todo y pegalo ahí.
6. Tocá **Deploy function** y esperá a que termine.
7. Entrá a la función `avisos`, abrí **Details** (o **Settings**), **apagá** la opción **Verify JWT** (puede decir "Enforce JWT verification") y guardá.

La función igual queda protegida: solo responde a tu propia base de datos, con un secreto que se crea solo.

## 2. Conectarla con la base

1. En el menú de la izquierda, entrá a **SQL Editor** y tocá **New query**.
2. Abrí `D:\mi-ciclo\supabase\3-avisos.sql` con el Bloc de notas, copiá todo y pegalo.
3. Tocá **Run**. Si aparece una advertencia, confirmá con **Run this query**. Tiene que terminar sin errores en rojo.

## 3. Activarlas en cada celu

**Vos (Samsung):** cerrá Órbita del todo y volvé a abrirla. Entrá a **Ajustes > Notificaciones > Activar notificaciones**, tocá **Permitir** y después **Mandar una de prueba**.

**Él (iPhone):** tiene que tener Órbita agregada a la pantalla de inicio (Safari > Compartir > Agregar a inicio) y abrirla desde ese ícono. Baja hasta **Notificaciones** y hace lo mismo. Necesita iOS 16.4 o más nuevo.

## Si la de prueba no llega

- En Samsung: Ajustes > Batería > Límites de uso en segundo plano, y fijate que Órbita y Chrome no estén "en suspensión".
- Si la app dice "Falta terminar la parte de Supabase", falta el paso 1 o el 2.
- En Supabase > Edge Functions > avisos > **Logs** se ven los errores. Sacale una captura y pasámela.
