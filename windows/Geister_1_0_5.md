# Geister Version Update

---

### Version 1.0.5 (20250418)

##### Client

1. Fixed the time display problem of Player1 and Player2 on the web page.


### Version 1.0.4 (20250418)

##### Local Server

1. Fixed the version error problem.


### Version 1.0.3 (20250415)

##### Client

1. Fixed the display problem of Player1 and Player2 on the web page.


### Version 1.0.2 (20250412)

##### Client

1. Modified web page layout, added statistics and time mode labels.


### Version 1.0.1 (20250222)

##### Client

1. Adjust the time display according to the modified time rule.
2. Fix the update game library function. From this version, the client can update game library directily if the version is not latest.

##### Local Server

1. Modify Time per move rule. (same as Server)
   Old: Total time = Time Limit + Time per move, if the user consumes the total time, got timeout judgement. 
   Now: if the user consumes the Time Limit, The next move must be made within the Time per move, or got timeout judgement.

##### Server

1. Modify Time per move rule.
   Old: Total time = Time Limit + Time per move, if the user consumes the total time, got timeout judgement. 
   Now: if the user consumes the Time Limit, The next move must be made within the Time per move, or got timeout judgement.
   

### Version 1.0.0 (20241125)

Add new game, Geister.