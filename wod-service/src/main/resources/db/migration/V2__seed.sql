-- wod-service seed data: classic CrossFit benchmarks ("The Girls" and the hero WOD Murph).
-- Loads are written as men/women (Rx). Line breaks inside the descriptions are literal (standard SQL, LF).
-- Demo WODs, results and PRs are loaded by DemoDataInitializer only when the "demo" Spring profile is active.

INSERT INTO benchmarks (name, description, type) VALUES
('Fran', '21-15-9 repeticiones de:
- Thrusters (43/29 kg)
- Pull-ups

Por tiempo.', 'FOR_TIME'),

('Grace', '30 Clean and Jerks (61/43 kg).

Por tiempo.', 'FOR_TIME'),

('Helen', '3 rondas de:
- 400 m de carrera
- 21 Kettlebell swings (24/16 kg)
- 12 Pull-ups

Por tiempo.', 'FOR_TIME'),

('Diane', '21-15-9 repeticiones de:
- Deadlifts (102/70 kg)
- Handstand push-ups

Por tiempo.', 'FOR_TIME'),

('Elizabeth', '21-15-9 repeticiones de:
- Squat cleans (61/43 kg)
- Ring dips

Por tiempo.', 'FOR_TIME'),

('Isabel', '30 Snatches (61/43 kg).

Por tiempo.', 'FOR_TIME'),

('Cindy', 'AMRAP de 20 minutos:
- 5 Pull-ups
- 10 Push-ups
- 15 Air squats

Anota rondas + repeticiones.', 'AMRAP'),

('Annie', '50-40-30-20-10 repeticiones de:
- Double-unders
- Sit-ups

Por tiempo.', 'FOR_TIME'),

('Karen', '150 Wall-ball shots (9/6 kg a 3/2,7 m).

Por tiempo.', 'FOR_TIME'),

('Murph', 'Por tiempo, con chaleco lastrado (9/6 kg):
- 1 milla (1,6 km) de carrera
- 100 Pull-ups
- 200 Push-ups
- 300 Air squats
- 1 milla (1,6 km) de carrera

Pull-ups, push-ups y squats se pueden fraccionar como se quiera, empezando y terminando con la carrera.', 'FOR_TIME');
