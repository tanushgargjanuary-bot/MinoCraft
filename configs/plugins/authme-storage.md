# AuthMeReloaded storage and cracked-mode safety

Set MySQL in the generated config for the exact AuthMeReloaded release. Set max registrations per IP to 2 only after confirming the option and behavior in that release. Enable documented login/register throttles.

Cracked mode requires online-mode=false and makes account identity spoofable without authentication. Require registration/login before gameplay, use a unique random AuthMe salt and strong DB credentials. Never prune AuthMe accounts by directly deleting guessed SQL rows.
