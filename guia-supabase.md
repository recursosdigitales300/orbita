# Guía: crear el lugar donde se guarda Órbita

Supabase es el servicio gratuito donde van a quedar guardados tus datos y los avisos. Te lleva unos 10 minutos. Los nombres de los botones pueden variar un poco si Supabase cambió su diseño.

## 1. Crear la cuenta

1. Entrá a **supabase.com** y tocá **Start your project**.
2. Elegí **Continue with GitHub** y usá la misma cuenta de GitHub que ya tenés.
3. Autorizá el acceso.

## 2. Crear la organización y el proyecto

Supabase primero te pide una "organización", que es como una carpeta donde van tus proyectos.

1. Tocá **New organization** y completá:
   - **Name:** `Personal` (o tu nombre)
   - **Type:** Personal
   - **Plan:** Free - $0/month
2. Tocá **Create organization**.
3. Ahí sí aparece **New project**. Tocalo.
2. Completá:
   - **Name:** `orbita`
   - **Database password:** tocá **Generate a password** y guardala en tu gestor de contraseñas. **No me la pases.**
   - **Region:** South America (São Paulo)
   - **Plan:** Free
3. Tocá **Create new project** y esperá un par de minutos a que termine de armarse.

## 3. Crear las tablas

1. En el menú de la izquierda, entrá a **SQL Editor**.
2. Tocá **New query**.
3. Abrí el archivo `D:\mi-ciclo\supabase\1-base-de-datos.sql`, copiá todo y pegalo en el editor.
4. Tocá **Run**. Tiene que decir **Success. No rows returned**.

## 4. Ajustar el inicio de sesión

1. Entrá a **Authentication** y después a **Sign In / Providers** (o **Providers**).
2. En **Email**, dejalo activado y **desactivá "Confirm email"**. Así ustedes dos pueden crear la cuenta sin esperar un mail de confirmación.
3. Guardá.

Cuando ustedes dos ya tengan la cuenta creada, vamos a cerrar el registro para que nadie más pueda crearse una.

## 5. Copiar los dos datos de conexión

1. Entrá a **Project Settings** (el engranaje) y después a **API Keys** o **Data API**.
2. Copiá la **Project URL** (empieza con `https://` y termina en `.supabase.co`).
3. Copiá la **Publishable key** (empieza con `sb_publishable_`). Si no aparece, usá la **anon public**.
4. Abrí `D:\mi-ciclo\config.js` con el Bloc de notas, pegá cada dato entre sus comillas y guardá.

**No copies nunca la secret key ni la service_role.** Esas no van en ningún lado.

## 6. Avisarme

Escribime "listo" en el chat, **sin pegar las claves**. Yo leo el archivo desde la carpeta.
