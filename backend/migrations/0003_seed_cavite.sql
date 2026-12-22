-- Region and the 10 Cavite landmarks (spec section 3). Generated from LAKBAY_FINAL.md.
-- Coordinates and radii are starting points: check each one on site before launch.
-- Safe to run again: existing rows are left alone, so switches an admin has changed are kept.

insert into public.regions (id, name, enabled)
values ('cavite', 'Cavite', true)
on conflict (id) do nothing;

insert into public.landmarks (id, region_id, name, town, description, lat, lng, radius_m, sort_order)
values
  ('aguinaldo-shrine', 'cavite', 'Aguinaldo Shrine', 'Kawit', 'The ancestral mansion of General Emilio Aguinaldo, where Philippine independence was declared on June 12, 1898. It is now a museum of revolutionary artifacts and antique furniture, and holds Aguinaldo''s tomb.', 14.4451, 120.9070, 150, 1),
  ('tagaytay-picnic-grove', 'cavite', 'Tagaytay Ridge & Picnic Grove', 'Tagaytay City', 'Cavite''s best-known highland getaway, with cool air and wide views of Taal Lake and Taal Volcano. Stay for bulalo and tawilis.', 14.1247, 120.9978, 500, 2),
  ('corregidor', 'cavite', 'Corregidor Island', 'Cavite City', 'The island fortress at the mouth of Manila Bay that defended the harbor in World War II. Visit the Malinta Tunnel, the Mile-Long Barracks and the Pacific War Memorial.', 14.3882, 120.5906, 3500, 3),
  ('sky-ranch', 'cavite', 'Sky Ranch Tagaytay', 'Tagaytay City', 'A family amusement park on the Tagaytay ridge. The Sky Eye Ferris wheel looks out over Taal Lake.', 14.0953, 120.9377, 300, 4),
  ('peoples-park', 'cavite', 'People''s Park in the Sky', 'Tagaytay City', 'A hilltop park on Mount Sungay, built on the unfinished ruins of a Marcos-era presidential mansion, with views across Cavite, Batangas and Laguna.', 14.1417, 121.0219, 300, 5),
  ('kaybiang-tunnel', 'cavite', 'Kaybiang Tunnel', 'Ternate and Maragondon', 'A 300-meter road tunnel through Mount Palay-Palay National Park that links Cavite to Nasugbu, Batangas. A favorite stop on road trips and motorcycle rides.', 14.2342, 120.6341, 400, 6),
  ('pico-de-loro', 'cavite', 'Mt. Pico de Loro', 'Maragondon and Ternate', 'A well-loved hike near Metro Manila, known for its rock monolith and views of Manila Bay and the West Philippine Sea.', 14.2139, 120.6462, 400, 7),
  ('katungkulan-beach', 'cavite', 'Boracay de Cavite', 'Ternate', 'Katungkulan Beach Resort, a quiet cove of fine gray sand inside the Gregorio Lim Marine Base, with a stone cliff wall and views of Corregidor Island.', 14.2670, 120.6290, 400, 8),
  ('bonifacio-trial-house', 'cavite', 'Bonifacio Trial House', 'Maragondon', 'The preserved ancestral house where Katipunan founder Andres Bonifacio and his brother Procopio were tried by a military tribunal in 1897.', 14.2743, 120.7370, 120, 9),
  ('balite-falls', 'cavite', 'Balite Falls', 'Amadeo', 'A waterfall and swimming spot in the greenery of Amadeo, the town known as the Coffee Capital of the Philippines.', 14.2110, 120.9224, 250, 10)
on conflict (id) do nothing;
