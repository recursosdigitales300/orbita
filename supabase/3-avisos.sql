-- Órbita · notificaciones
-- Pegar entero en Supabase > SQL Editor, y tocar Run. Se puede correr más de una vez.
-- Antes tiene que estar creada la función "avisos" (2-funcion-avisos.ts).

create extension if not exists pg_net;
create extension if not exists pg_cron;

-- Configuración que solo ve el servidor (el secreto y las claves se crean solos)
create table if not exists public.avisos_config (
  id      int primary key default 1 check (id = 1),
  url     text not null,
  secreto text not null default gen_random_uuid()::text || gen_random_uuid()::text,
  publica text,
  privada jsonb
);
alter table public.avisos_config enable row level security;  -- sin reglas: solo el servidor
revoke all on public.avisos_config from anon, authenticated;
insert into public.avisos_config (id, url)
  values (1, 'https://hnqrkdhbjhrunxlifhjr.supabase.co/functions/v1/avisos')
  on conflict (id) do update set url = excluded.url;

grant usage on schema public to service_role;
grant select, update on public.avisos_config to service_role;
grant select on public.datos, public.vinculos, public.notas to service_role;
grant select, delete on public.suscripciones to service_role;
grant select, insert, delete on public.avisos_enviados to service_role;

-- Llamar a la función
create or replace function public.llamar_avisos(pedido jsonb) returns void
language plpgsql security definer set search_path = '' as $$
declare c public.avisos_config;
begin
  select * into c from public.avisos_config where id = 1;
  perform net.http_post(
    url := c.url, body := pedido,
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-orbita', c.secreto),
    timeout_milliseconds := 20000);
end $$;
revoke all on function public.llamar_avisos(jsonb) from public, anon, authenticated;

-- La app pide la clave pública para anotar el celu
create or replace function public.clave_avisos() returns text
language sql stable security definer set search_path = '' as $$
  select publica from public.avisos_config where id = 1;
$$;
revoke all on function public.clave_avisos() from public, anon;
grant execute on function public.clave_avisos() to authenticated;

-- Botón "Mandar una de prueba": solo a los celus de quien lo toca
create or replace function public.probar_aviso() returns void
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Sin sesión'; end if;
  perform public.llamar_avisos(jsonb_build_object('prueba', auth.uid()));
end $$;
revoke all on function public.probar_aviso() from public, anon;
grant execute on function public.probar_aviso() to authenticated;

-- Notita nueva: avisar en el momento (si el aviso falla, la notita se manda igual)
create or replace function public.avisar_notita() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  begin
    perform public.llamar_avisos(jsonb_build_object('nota', new.id));
  exception when others then
    raise warning 'No se pudo avisar la notita: %', sqlerrm;
  end;
  return new;
end $$;
revoke all on function public.avisar_notita() from public, anon, authenticated;
drop trigger if exists avisar_notita on public.notas;
create trigger avisar_notita after insert on public.notas
  for each row execute function public.avisar_notita();

-- Cada 5 minutos: pastilla y avisos de fase. Una vez por día: limpiar el registro viejo
select cron.schedule('orbita-avisos', '*/5 * * * *', $$select public.llamar_avisos('{}'::jsonb)$$);
select cron.schedule('orbita-limpieza', '30 7 * * *', $$delete from public.avisos_enviados where dia < current_date - 60$$);

-- Primera llamada: crea las claves
select public.llamar_avisos('{}'::jsonb);
