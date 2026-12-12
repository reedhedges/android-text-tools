
Little tools to help do stuff on android: Calendar text parser.

(Google calendar actually used to do this at one point but doesn't any longer?)

Parse free form text to to create an event in Google Calendar. 
Accept text as an intent handler from other apps.
The text might be plain text or HTML.
Find likely date(s), time(s), description, locations, URLs.  
If the text in HTML, just look for links. Strip out all other formatting. (But maybe bold or a heading tag indicates a title.)   For example, `<p><b><a href="http://foo.bar/baz">Link</a></b></p>` should just become `Link <http://foo.bar/baz>`
(If no date is found, display a warning with cancel/ok.)
After parsing the text, send the event to Google Calendar app as a new event.  
Load time for the app must be as fast as possible.
User should be able to use any language, and any date and time format including US/European and 12/24 hour times.
If the date is missing information (e.g. year, month, or a date but does have a weekday), find next most likely date.
If the user launches the app rather than activating it with an intent from another app, then show a text box the user can paste text into.
If launched manually, then show a small UI, user can paste text from clipboard. Show a standard text box and also display contents of clipboard with "Paste from clipboard" button.

(Future ideas don't implement yet: Next step: fetch from URL and parse HTML web page??  Next step: find multiple events and let user browse through them, choose one to add to calendar, then continue browsing.)

Example texts:

```
Tomorrow at 5pm in room 37
```

```
Date: 12/20/2026 11:30 AM - Foo Deadline
```

```
Super Important Event When: Sunday, December 6 at 9:00 AM Where: 65 Foobar St, Suite 9 (Third Floor), Boston MA.
```

```
Wendy will give you a call on the 7th at 4pm
```

```
quick check in on Friday around 3pm. Call Mary at 123-867-5309.
```

```
Don't miss this event Sunday Nov. 29th 4-6pm at the VCC!
```

```
Tree Lighting at Memorial Park at 5pm.
```

```
’Berg New Works Tickets
NOW ON SALE!

March 18-21, 2027
Tickets for these performances are very limited!
```


```
 Performances:
 Thursday, March 18 @ 8 pm
 Saturday, March 20 @ 2 pm

Reserve Tickets Here for Show Pairing 1: https://ci.ovationtix.com/34754/production/1297479
```


```
<br>
Your appointment with Christine at Keene Massage Therapy, Keene Office, on
Monday, November 23 at 11:00 AM is now scheduled. I look forward to seeing
you!&nbsp;<br>
<br>
You can visit <a href="http://someurlnowanonymized.com/foo&bar=baz?key=12345&something=somethingelse">this link</a> to view or modify your appointment.<div class="last"><br><div class="last">Cancellation (&amp; no show) policy: 50% fee charged i
f less than 24 hr notice<br>
<br>
Thank you,<div class=""><br></div><div class="last"><br class="">
Keene Massage Therapy<div class="last">&nbsp;keenemassagetherapy@gmail.com</div>
```

```
PyData Global 2026 is coming December 9–10
```

```
Coffee with Jon on Wednesday at 8:15am, Bluebird Cafe.
```

```
The recital is May 3 at 2pm in the school auditorium.
```

```
You're confirmed for a haircut on Tuesday, March 10 at 4:45 PM with Alex.
```

```
Neighborhood meeting, April 7, 6:30–8:00pm, town library.
```

```
Mom's appointment is the 14th at 10:30, with Dr. Shah.  Office is on Elm Street.
```

```
Flight arrives Sunday at 9:40pm, Terminal C.
```

```
Game night Friday at 7pm at our place!
```

```
Keynote starts December 2 at 9:00 AM, Grand Hall.
```

```
Meet at the East Pond trail at 9 on saturday
```

```
Keynote starts Dec- ember 2 at 9:00 AM, Grand Hall.
```

```
Coffee with Jon on Wednes   day at 8:15am, Bluebird Cafe.
```

```
You're confirmed for a haircut on Tues-day, March 10 at 4:45 PM with Alex.
```

```
Don't miss the picnic on Aug ust 15 at 1pm in the park.
```

```
Conference opens Sep–tember 8 at 10:00 AM, Hall B.
```

```
*** Meeting *** on Friday at 3pm in room <37>! ~~confirm~~
```

```
Service - Thursday, December 24 at 5 p.m.
```

```
Choir rehearsal Jan. 12 from 5-6 p.m.
```

```
Team sync for Friday at 3pm
```

```
Board meeting on March 3 at 10 a.m.
```


