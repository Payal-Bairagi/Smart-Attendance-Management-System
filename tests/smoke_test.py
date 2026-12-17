"""Run against a fresh demo server (creates test records, so use a disposable database)."""
import base64, datetime, json, os, urllib.request, urllib.parse, urllib.error, http.cookiejar, uuid
from zoneinfo import ZoneInfo
BASE = os.getenv("ATTENDANCE_URL", "http://localhost:8083")
class Client:
    def __init__(self):
        self.opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
        self.csrf=None
    def req(self,path,method="GET",body=None,expected=200,content_type="application/json",csrf=True):
        headers={}
        if method!="GET" and csrf:
            if self.csrf is None:self.csrf=self.req("/auth/csrf")
            headers[self.csrf["header"]]=self.csrf["token"]
        if body is not None:
            headers["Content-Type"]=content_type
            if content_type=="application/json":body=json.dumps(body).encode()
            elif isinstance(body,str):body=body.encode()
        request=urllib.request.Request(BASE+"/api"+path,data=body,method=method,headers=headers)
        try:res=self.opener.open(request,timeout=20)
        except urllib.error.HTTPError as e:res=e
        data=res.read()
        assert res.status==expected,(path,method,res.status,expected,data[:500])
        return json.loads(data) if data else None
    def login(self,role):
        self.req("/auth/login","POST",urllib.parse.urlencode({"email":role+"@attendance.demo","password":role.capitalize()+"@123"}),expected=204,content_type="application/x-www-form-urlencoded")
        self.csrf=self.req("/auth/csrf")
        assert self.req("/auth/me")["role"]==role.upper()
def run():
    a,t,s=Client(),Client(),Client()
    Client().req("/auth/me",expected=401)
    a.login("admin");t.login("teacher");s.login("student")
    print("PASS: login and anonymous access rejection")
    assert s.req("/users",expected=403)
    a.req("/users","POST",{"name":"Test Student","email":"test-"+uuid.uuid4().hex+"@example.com","password":"Test@123","role":"STUDENT","rollNumber":"T-"+uuid.uuid4().hex[:8]})
    print("PASS: role restriction and user creation")
    courses=t.req("/courses");c=courses[0];sid=s.req("/auth/me")["id"];other=next(x["id"] for x in c["students"] if x["id"]!=sid)
    payload={"courseId":c["id"],"date":datetime.datetime.now(ZoneInfo("Asia/Kolkata")).date().isoformat(),"topic":"Smoke test"}
    t.req("/sessions","POST",payload,expected=403,csrf=False)
    session=t.req("/sessions","POST",payload);path="/sessions/"+str(session["id"])
    s.req(path+"/records","PUT",{"marks":[{"studentId":sid,"status":"PRESENT"}]},expected=403)
    t.req(path+"/records","PUT",{"marks":[{"studentId":other,"status":"LATE"}]})
    print("PASS: CSRF, teacher manual attendance and student write restriction")
    qr=t.req(path+"/qr","POST",{"minutes":5})
    old=qr
    qr=t.req(path+"/qr","POST",{"minutes":5})
    s.req("/checkin","POST",{"token":old["token"]},expected=400)
    png=base64.b64decode(qr["image"].split(",")[1])
    boundary="----AttendanceSmoke"+uuid.uuid4().hex
    body=(f"--{boundary}\r\nContent-Disposition: form-data; name=\"image\"; filename=\"qr.png\"\r\nContent-Type: image/png\r\n\r\n").encode()+png+f"\r\n--{boundary}--\r\n".encode()
    result=s.req("/checkin/image","POST",body,content_type="multipart/form-data; boundary="+boundary)
    assert result["myStatus"]=="PRESENT"
    s.req("/checkin","POST",{"token":qr["token"]},expected=400)
    print("PASS: QR PNG generation/decoding, rotation and duplicate prevention")
    own=s.req(path+"/records");assert len(own)==1 and own[0]["studentId"]==sid
    close=t.req(path+"/close","POST");assert close["closed"] and close["unmarked"]==0 and close["absent"]==close["total"]-2
    s.req("/checkin","POST",{"token":qr["token"]},expected=400)
    t.req(path+"/records","PUT",{"marks":[{"studentId":other,"status":"PRESENT"}]})
    assert s.req("/reports")
    assert t.req("/dashboard")["sessions"]>=1
    print("PASS: private student history, closing, corrections and reports")
    s.req("/auth/logout","POST",expected=204)
    s.req("/auth/me",expected=401)
    print("PASS: logout")
if __name__=="__main__":run()
