ALTER TABLE properties
    ADD COLUMN district VARCHAR(20) NULL COMMENT 'empty only for properties added before districts' AFTER area,
    ADD INDEX ix_properties_district (district, area);

-- These are the areas the form suggested before. All of them are in the Colombo district.
UPDATE properties SET district = 'COLOMBO'
WHERE area IN ('Battaramulla', 'Colombo 3', 'Colombo 4', 'Colombo 5', 'Colombo 6', 'Colombo 7', 'Dehiwala', 'Kaduwela',
    'Kotte', 'Maharagama', 'Malabe', 'Moratuwa', 'Mount Lavinia', 'Nugegoda', 'Piliyandala', 'Rajagiriya');
