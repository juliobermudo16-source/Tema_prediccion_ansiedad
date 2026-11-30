-- Esquema del servidor (Supabase / PostgreSQL) para la app de registro de gastos.
-- Ejecutar en el SQL Editor de Supabase.

create table if not exists public.gastos (
  id uuid primary key,
  codigo_participante text not null,
  fecha_hora text not null,
  monto numeric(10,2) not null check (monto > 0),
  comercio text,
  comercio_categoria text not null,
  medio_pago text not null check (medio_pago in ('Yape','Plin')),
  forma_registro text not null check (forma_registro in ('OCR','manual')),
  nivel_ansiedad int not null check (nivel_ansiedad between 0 and 4),
  para_sentirme_mejor boolean not null,
  creado_en text,
  recibido_en timestamptz default now()
);

create table if not exists public.ingresos (
  id uuid primary key,
  codigo_participante text not null,
  fecha text not null,
  monto numeric(10,2),
  fuente text,
  recibido_en timestamptz default now()
);

-- Seguridad: la app (clave anon) solo puede INSERTAR; nadie puede leer desde la app.
alter table public.gastos enable row level security;
alter table public.ingresos enable row level security;
drop policy if exists "app inserta gastos" on public.gastos;
drop policy if exists "app inserta ingresos" on public.ingresos;
create policy "app inserta gastos" on public.gastos for insert to anon with check (true);
create policy "app inserta ingresos" on public.ingresos for insert to anon with check (true);

-- Funciones que usa la app: insertan los registros y omiten los repetidos (si se reenvían).
create or replace function public.registrar_gastos(datos jsonb)
returns integer language plpgsql security definer set search_path = public as $$
declare n integer;
begin
  insert into public.gastos (id,codigo_participante,fecha_hora,monto,comercio,comercio_categoria,medio_pago,forma_registro,nivel_ansiedad,para_sentirme_mejor,creado_en)
  select (e->>'id')::uuid, e->>'codigo_participante', e->>'fecha_hora', (e->>'monto')::numeric, e->>'comercio', e->>'comercio_categoria',
         e->>'medio_pago', e->>'forma_registro', (e->>'nivel_ansiedad')::int, (e->>'para_sentirme_mejor')::boolean, e->>'creado_en'
  from jsonb_array_elements(datos) e
  on conflict (id) do nothing;
  get diagnostics n = row_count;
  return n;
end $$;

create or replace function public.registrar_ingresos(datos jsonb)
returns integer language plpgsql security definer set search_path = public as $$
declare n integer;
begin
  insert into public.ingresos (id,codigo_participante,fecha,monto,fuente)
  select (e->>'id')::uuid, e->>'codigo_participante', e->>'fecha', nullif(e->>'monto','')::numeric, e->>'fuente'
  from jsonb_array_elements(datos) e
  on conflict (id) do nothing;
  get diagnostics n = row_count;
  return n;
end $$;

revoke all on function public.registrar_gastos(jsonb) from public;
revoke all on function public.registrar_ingresos(jsonb) from public;
grant execute on function public.registrar_gastos(jsonb) to anon;
grant execute on function public.registrar_ingresos(jsonb) to anon;
