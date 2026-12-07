
Little tools to help do stuff on android:

1. Calendar text parser.

(Google calendar actually used to do this at one point but doesn't any longer?)

Parse free form text to to create an event in Google Calendar. 
Find date(s), time(s), description, locations, URLs.  
Accept shared text (intent) from another app, or show a small UI when user opens this app and user can
paste text from clipboard (show a standard text box and also display contents of clipboard with "Paste from clipboard" button.)   
(If no date is found, display a warning with cancel/ok.)
After parsing the text, send the event to Google Calendar app as a new event.  
Load time for the app must be as fast as possible.
User should be able to use any language, and any date and time format including US/European and 12/24 hour times.

(Future ideas don't implement yet: Next step: fetch from URL and parse HTML web page.  Next step: find multiple events and let user browse through them, choose one to add to calendar, then continue browsing.)

Example texts:

Tomorrow at 5pm in room 37

Date: 12/20/2026 11:30 AM - Foo Deadline

Super Important Event When: Sunday, December 6 at 9:00 AM Where: 65 Foobar St, Suite 9 (Third Floor), Boston MA.

Wendy will give you a call on the 7th at 4pm

quick check in on Friday around 3pm. Call Mary at 123-867-5309.

Don't miss this event Sunday Nov. 29th 4-6pm at the VCC!

Tree Lighting at Memorial Park at 5pm.

2. Multi search

Show a UI to divide a chunk of text into multiple chunks and open each as a search in web browser.  Try to automatically do it if it looks like a list otherwise let user select each. 
