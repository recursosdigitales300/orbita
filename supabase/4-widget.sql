-- Órbita · marcas del widget de Android
-- Pegar entero en Supabase > SQL Editor > New query, y tocar Run. Se puede correr más de una vez.

-- El widget nunca escribe sobre tus datos: deja acá qué marcaste, y Órbita lo incorpora al abrirse.
create table if not exists public.marcas_widget (
  id      bigint generated always as identity primary key,
  user_id uuid not null default auth.uid() references auth.users on delete cascade,
  tarea   text not null check (char_length(tarea) <= 60),
  clave   date not null,      -- el día que tocaba
  hecha   boolean not null,   -- false: la desmarcó
  dia     date not null,      -- el día en que la marcó
  creado  timestamptz not null default now()
);

alter table public.marcas_widget enable row level security;
revoke all on public.marcas_widget from anon, authenticated;
grant select, insert, delete on public.marcas_widget to authenticated;

drop policy if exists "marcas propias" on public.marcas_widget;
create policy "marcas propias" on public.marcas_widget
  for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

select 'Listo: el widget ya puede marcar pendientes' as resultado;
