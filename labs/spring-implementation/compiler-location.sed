# Only a submitted source location. Exclude test sources and all compiler prose.
s@^\[ERROR\] /tmp/lab/src/main/java/com/example/reservation/(ReservationController|ReservationService|ProductRepository)\.java:\[([1-9][0-9]{0,3}),([1-9][0-9]{0,4})\].*$@SOURCE|\1.java|\2|\3@p
t found
b
:found
q
