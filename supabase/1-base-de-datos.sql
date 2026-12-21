-- Órbita · base de datos
-- Pegar entero en Supabase > SQL Editor > New query, y tocar Run.

-- 1. Tablas ---------------------------------------------------------------

-- Todo lo que anotás (solo lo ve tu usuario)
create table if not exists public.datos (
  user_id     uuid primary key references auth.users on delete cascade,
  contenido   jsonb not null default '{}'::jsonb,
  actualizado timestamptz not null default now()
);

-- La parte que elegiste compartir (la ve tu pareja)
create table if not exists public.compartido (
  user_id     uuid primary key references auth.users on delete cascade,
  contenido   jsonb not null default '{}'::jsonb,
  actualizado timestamptz not null default now()
);

-- Quién está conectado con quién
create table if not exists public.vinculos (
  duena  uuid primary key references auth.users on delete cascade,
  pareja uuid not null unique references auth.users on delete cascade,
  creado timestamptz not null default now(),
  check (duena <> pareja)
);

-- Códigos para conectar a tu pareja (duran 2 días)
create table if not exists public.invitaciones (
  codigo text primary key,
  duena  uuid not null references auth.users on delete cascade,
  expira timestamptz not null default now() + interval '2 days'
);

-- Notitas entre ustedes
create table if not exists public.notas (
  id     bigint generated always as identity primary key,
  de     uuid not null references auth.users on delete cascade,
  para   uuid not null references auth.users on delete cascade,
  texto  text not null check (char_length(texto) between 1 and 500),
  creado timestamptz not null default now(),
  leida  boolean not null default false
);

-- Celulares donde llegan las notificaciones
create table if not exists public.suscripciones (
  endpoint text primary key,
  user_id  uuid not null references auth.users on delete cascade,
  p256dh   text not null,
  auth     text not null,
  zona     text not null default 'America/Argentina/Buenos_Aires',
  creado   timestamptz not null default now()
);

-- Registro interno para no mandar el mismo aviso dos veces
create table if not exists public.avisos_enviados (
  user_id uuid not null references auth.users on delete cascade,
  tipo    text not null,
  dia     date not null,
  primary key (user_id, tipo, dia)
);

-- 2. Seguridad: cada fila solo la ve quien corresponde ----------------------

-- Acceso de la app a las tablas (solo con sesión iniciada; las reglas de abajo filtran qué filas)
grant usage on schema public to authenticated;
grant select, insert, update, delete on public.datos, public.compartido, public.invitaciones, public.suscripciones to authenticated;
grant select, delete on public.vinculos to authenticated;
grant select, insert, update, delete on public.notas to authenticated;
revoke all on public.datos, public.compartido, public.vinculos, public.invitaciones, public.notas, public.suscripciones, public.avisos_enviados from anon;
revoke all on public.avisos_enviados from authenticated;

alter table public.datos           enable row level security;
alter table public.compartido      enable row level security;
alter table public.vinculos        enable row level security;
alter table public.invitaciones    enable row level security;
alter table public.notas           enable row level security;
alter table public.suscripciones   enable row level security;
alter table public.avisos_enviados enable row level security;  -- sin reglas: solo el servidor

-- ¿Esta persona es pareja de la dueña?
create or replace function public.es_mi_duena(d uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from vinculos where duena = d and pareja = auth.uid());
$$;

-- ¿Estas dos personas están conectadas (en cualquier sentido)?
create or replace function public.conectados(a uuid, b uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from vinculos where (duena = a and pareja = b) or (duena = b and pareja = a));
$$;

drop policy if exists "datos propios" on public.datos;
create policy "datos propios" on public.datos
  for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

drop policy if exists "compartido: leer propio o de mi duena" on public.compartido;
create policy "compartido: leer propio o de mi duena" on public.compartido
  for select to authenticated using (user_id = auth.uid() or public.es_mi_duena(user_id));
drop policy if exists "compartido: escribir propio" on public.compartido;
create policy "compartido: escribir propio" on public.compartido
  for insert to authenticated with check (user_id = auth.uid());
drop policy if exists "compartido: actualizar propio" on public.compartido;
create policy "compartido: actualizar propio" on public.compartido
  for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
drop policy if exists "compartido: borrar propio" on public.compartido;
create policy "compartido: borrar propio" on public.compartido
  for delete to authenticated using (user_id = auth.uid());

drop policy if exists "vinculos: ver los mios" on public.vinculos;
create policy "vinculos: ver los mios" on public.vinculos
  for select to authenticated using (duena = auth.uid() or pareja = auth.uid());
drop policy if exists "vinculos: desconectar" on public.vinculos;
create policy "vinculos: desconectar" on public.vinculos
  for delete to authenticated using (duena = auth.uid() or pareja = auth.uid());

drop policy if exists "invitaciones propias" on public.invitaciones;
create policy "invitaciones propias" on public.invitaciones
  for all to authenticated using (duena = auth.uid()) with check (duena = auth.uid());

drop policy if exists "notas: ver" on public.notas;
create policy "notas: ver" on public.notas
  for select to authenticated using (de = auth.uid() or para = auth.uid());
drop policy if exists "notas: mandar" on public.notas;
create policy "notas: mandar" on public.notas
  for insert to authenticated with check (de = auth.uid() and public.conectados(de, para));
drop policy if exists "notas: marcar leida" on public.notas;
create policy "notas: marcar leida" on public.notas
  for update to authenticated using (para = auth.uid()) with check (para = auth.uid());
drop policy if exists "notas: borrar las mias" on public.notas;
create policy "notas: borrar las mias" on public.notas
  for delete to authenticated using (de = auth.uid() or para = auth.uid());

drop policy if exists "suscripciones propias" on public.suscripciones;
create policy "suscripciones propias" on public.suscripciones
  for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

-- 3. Conectar a la pareja con un código ------------------------------------

create or replace function public.aceptar_invitacion(c text) returns boolean
language plpgsql security definer set search_path = public as $$
declare d uuid;
begin
  select duena into d from invitaciones where codigo = upper(trim(c)) and expira > now();
  if d is null then raise exception 'Código inválido o vencido'; end if;
  if d = auth.uid() then raise exception 'Ese código es tuyo: lo tiene que usar tu pareja'; end if;
  insert into vinculos (duena, pareja) values (d, auth.uid())
    on conflict (duena) do update set pareja = excluded.pareja, creado = now();
  delete from invitaciones where duena = d;
  return true;
end $$;

revoke all on function public.aceptar_invitacion(text) from public, anon;
grant execute on function public.aceptar_invitacion(text) to authenticated;
