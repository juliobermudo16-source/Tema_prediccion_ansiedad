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
