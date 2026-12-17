'use strict';
const $=s=>document.querySelector(s), content=$('#content'), modal=$('#modal');
let me,csrf,page='dashboard',courseCache=[],reportRows=[],sessionId=null,toastTimer;
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const date=v=>v?new Date(v.length===10?v+'T00:00:00':v).toLocaleDateString('en-IN',{day:'numeric',month:'short',year:'numeric'}):'—';
const today=()=>{const parts=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(new Date());const p=Object.fromEntries(parts.map(x=>[x.type,x.value]));return p.year+'-'+p.month+'-'+p.day;};
const badge=(v,klass=v.toLowerCase())=>'<span class="badge '+esc(klass)+'">'+esc(v.replaceAll('_',' ').toLowerCase())+'</span>';
const staff=()=>me.role!=='STUDENT', admin=()=>me.role==='ADMIN';
const initials=s=>s.split(/\s+/).slice(0,2).map(x=>x[0]).join('').toUpperCase();
function toast(msg,error=false){let t=$('#toast');t.textContent=msg;t.className=error?'error':'';t.style.display='block';clearTimeout(toastTimer);toastTimer=setTimeout(()=>t.style.display='none',4200)}
async function api(path,method='GET',body){
  const headers={};if(method!=='GET'){if(!csrf)csrf=await api('/auth/csrf');headers[csrf.header]=csrf.token}
  if(body!==undefined&&!(body instanceof FormData)&&!(body instanceof URLSearchParams)){headers['Content-Type']='application/json';body=JSON.stringify(body)}
  let res=await fetch('/api'+path,{method,headers,body,credentials:'same-origin'});
  if(!res.ok){let e={};try{e=await res.json()}catch{};throw new Error(e.message||({401:'Invalid credentials or session expired. Please sign in again.',403:'Access denied. If your session expired, please sign in again.',413:'Image is too large. Maximum 5 MB.'}[res.status])||'Request failed ('+res.status+')')}
  if(res.status===204||res.headers.get('content-length')==='0')return null;
  let t=await res.text();return t?JSON.parse(t):null;
}
function loginView(){me=null;csrf=null;$('#app').hidden=true;$('#login').hidden=false;$('#demo-box').hidden=true;api('/auth/config').then(c=>$('#demo-box').hidden=!(c&&c.demo)).catch(()=>{});}
async function start(){try{me=await api('/auth/me');csrf=await api('/auth/csrf');showApp()}catch{loginView()}}
$('#login-form').addEventListener('submit',async e=>{
  e.preventDefault();let b=e.target.querySelector('button');b.disabled=true;
  try{csrf=await api('/auth/csrf');await api('/auth/login','POST',new URLSearchParams(new FormData(e.target)));csrf=await api('/auth/csrf');me=await api('/auth/me');e.target.reset();showApp()}catch(err){toast(err.message,true)}finally{b.disabled=false}
});
document.querySelectorAll('[data-demo]').forEach(b=>b.onclick=()=>{let r=b.dataset.demo,f=$('#login-form');f.email.value=r+'@attendance.demo';f.password.value=r[0].toUpperCase()+r.slice(1)+'@123';});
$('#logout-btn').onclick=async()=>{try{await api('/auth/logout','POST');loginView()}catch(e){toast(e.message,true)}};
$('#menu-btn').onclick=()=>$('#sidebar').classList.toggle('visible');
$('#password-btn').onclick=()=>openForm('Change password','<label>Current password<input name="currentPassword" type="password" required autocomplete="current-password"></label><label>New password<input name="newPassword" type="password" minlength="8" maxlength="72" required autocomplete="new-password"></label>',async d=>{await api('/auth/password','POST',d);toast('Password changed.');});
function showApp(){
  $('#login').hidden=true;$('#app').hidden=false;$('#role-label').textContent=me.role[0]+me.role.slice(1).toLowerCase();
  $('#profile').innerHTML='<div class="avatar">'+esc(initials(me.name))+'</div><div><strong>'+esc(me.name)+'</strong><small>'+esc(me.role.toLowerCase())+'</small></div>';
  const entries=[['dashboard','◫','Dashboard'],['courses','▤','Courses'],['sessions','▦',staff()?'Attendance sessions':'My attendance'],...(!staff()?[['checkin','▣','QR check-in']]:[]),['reports','▥','Reports'],...(admin()?[['users','♙','Users']]:[])];
  $('#nav').innerHTML=entries.map(([id,icon,title])=>'<button class="nav-button" data-page="'+id+'"><span class="nav-symbol">'+icon+'</span><span>'+title+'</span></button>').join('');
  $('#nav').onclick=e=>{let b=e.target.closest('[data-page]');if(b)navigate(b.dataset.page)};navigate('dashboard');
}
function title(name,sub,actions=''){return '<div class="heading"><div><h1>'+esc(name)+'</h1><p>'+esc(sub)+'</p></div><div class="actions">'+actions+'</div></div>'}
function btn(label,id,primary=false){return '<button id="'+id+'" class="'+(primary?'primary':'')+'">'+esc(label)+'</button>'}
function table(headers,rows){return '<div class="table-wrap"><table><thead><tr>'+headers.map(h=>'<th>'+esc(h)+'</th>').join('')+'</tr></thead><tbody>'+(rows.length?rows.map(r=>'<tr>'+r.map(c=>'<td>'+c+'</td>').join('')+'</tr>').join(''):'<tr><td class="empty" colspan="'+headers.length+'">No records found.</td></tr>')+'</tbody></table></div>'}
function panel(html){return '<section class="panel">'+html+'</section>'}
function stat(label,value,desc,icon){return '<div class="stat"><span class="stat-icon">'+icon+'</span><small>'+label+'</small><strong>'+value+'</strong><p>'+desc+'</p></div>'}
function bind(id,fn){let b=$('#'+id);if(b)b.onclick=fn}
function onRows(fn){content.onclick=e=>{let b=e.target.closest('[data-action]');if(b)fn(b.dataset.action,Number(b.dataset.id),b)}}
async function navigate(p,id=null){
  page=p;sessionId=id;$('#sidebar').classList.remove('visible');content.onclick=null;
  document.querySelectorAll('[data-page]').forEach(b=>b.classList.toggle('active',b.dataset.page===(p==='records'?'sessions':p)));
  $('#breadcrumb').textContent=({dashboard:'Overview',courses:'Courses',sessions:'Attendance',records:'Session details',reports:'Reports',users:'Users',checkin:'QR check-in'})[p];
  content.innerHTML='<div class="loading">Loading…</div>';
  try{await ({dashboard:dashboard,courses:coursesPage,sessions:sessionsPage,records:recordsPage,reports:reportsPage,users:usersPage,checkin:checkinPage}[p])()}catch(e){content.innerHTML=panel('<p>'+esc(e.message)+'</p><button id="retry">Try again</button>');bind('retry',()=>navigate(p,id));toast(e.message,true)}
}
function openModal(name,body){$('#modal-inner').innerHTML='<div class="modal-head"><h2>'+esc(name)+'</h2><button id="modal-close" aria-label="Close">×</button></div>'+body;$('#modal-close').onclick=()=>modal.close();if(!modal.open)modal.showModal()}
function openForm(name,fields,handler,label='Save'){
  openModal(name,'<form id="modal-form">'+fields+'<div class="modal-actions"><button type="button" id="cancel">Cancel</button><button class="primary" type="submit">'+esc(label)+'</button></div></form>');
  $('#cancel').onclick=()=>modal.close();$('#modal-form').onsubmit=async e=>{e.preventDefault();let b=e.target.querySelector('[type=submit]');b.disabled=true;try{await handler(Object.fromEntries(new FormData(e.target)),e.target);modal.close()}catch(err){toast(err.message,true)}finally{b.disabled=false}}
}
function selectOptions(list,value,label,selected){return list.map(a=>'<option value="'+esc(value(a))+'" '+(String(value(a))===String(selected)?'selected':'')+'>'+esc(label(a))+'</option>').join('')}
function courseSelect(cs,selected,all=false){return (all?'<option value="">All courses</option>':'')+selectOptions(cs,c=>c.id,c=>c.code+' — '+c.title,selected)}
async function dashboard(){
 const d=await api('/dashboard'), total=d.present+d.late+d.absent;
 content.innerHTML=title('Hello, '+me.name.split(' ')[0]+'!','Here’s your attendance overview.',btn(staff()?'New session':'Check in', 'main-action',true))+
 '<div class="stats">'+stat('Courses',d.courses,'Assigned courses','▤')+stat(staff()?'Enrolled students':'Total sessions',staff()?d.students:d.sessions,staff()?'Unique students':'All your sessions','♙')+stat('Attendance rate',total?d.percentage+'%':'—','Closed sessions only','%')+stat('Open sessions',d.openSessions,'Currently accepting attendance','◷')+'</div>'+
 '<div class="grid-two">'+panel('<div class="panel-header"><h3>Attendance breakdown</h3><small>Closed sessions</small></div><div class="donut-wrap"><div class="donut" style="--p:'+d.percentage+'%"><div><strong>'+(total?d.percentage+'%':'—')+'</strong><small>Attendance</small></div></div><div class="legend"><div><span><i class="dot" style="background:#1e644f"></i>Present</span><strong>'+d.present+'</strong></div><div><span><i class="dot" style="background:#dca650"></i>Late</span><strong>'+d.late+'</strong></div><div><span><i class="dot" style="background:#e8b5af"></i>Absent</span><strong>'+d.absent+'</strong></div></div></div>')+
 '<section class="panel dashboard-tip"><h3>'+ (staff()?'Start a classroom session':'Never miss a check-in')+'</h3><p>'+(staff()?'Create a session, mark attendance from your roster or generate a time-limited QR code for students.':'Use your teacher’s QR code to check in, and review your attendance by course.')+'</p>'+btn(staff()?'Manage sessions':'My attendance','tip-action')+'<p style="font-size:12px">Reports count Present and Late as attended. A rate below 75% is flagged.</p></section></div>'+
 panel('<div class="panel-header"><h3>Recent sessions</h3><button id="all-sessions" class="link-button">View all →</button></div>'+sessionTable(d.recent));
 bind('main-action',()=>staff()?newSession():navigate('checkin'));bind('tip-action',()=>navigate('sessions'));bind('all-sessions',()=>navigate('sessions'));onRows((a,id)=>navigate('records',id));
}
function sessionTable(rows){return table(['Date','Course / session','Status',staff()?'Attendance':'My status',''],rows.map(s=>[esc(date(s.date)),'<strong>'+esc(s.courseCode)+'</strong><small>'+esc(s.topic)+'</small>',badge(s.closed?'Closed':'Open'),staff()?esc(s.present+s.late)+' / '+esc(s.total):badge(s.myStatus||'UNMARKED'),'<button data-action="view" data-id="'+s.id+'">View</button>']))}
async function coursesPage(){
 courseCache=await api('/courses');
 content.innerHTML=title('Courses',staff()?'Manage courses and enrolled students.':'Your enrolled courses.',admin()?btn('＋ New course','new-course',true):'')+
 '<div class="course-grid">'+(courseCache.length?courseCache.map(c=>'<article class="course-card"><span class="course-code">'+esc(c.code)+'</span><h3>'+esc(c.title)+'</h3><p>'+esc(c.teacher.name)+(staff()?' · '+c.students.length+' enrolled':'')+'</p>'+(staff()?'<button data-action="enroll" data-id="'+c.id+'">Manage roster →</button>':'<button data-action="courseReports" data-id="'+c.id+'">View attendance →</button>')+'</article>').join(''):'<p class="empty">No courses assigned.</p>')+'</div>';
 bind('new-course',async()=>{try{let users=(await api('/users')).filter(u=>u.active&&u.role==='TEACHER');openForm('New course','<label>Course code<input name="code" placeholder="CS301" required maxlength="30"></label><label>Course name<input name="title" required maxlength="120"></label><label>Teacher<select name="teacherId" required><option value="">Select teacher</option>'+selectOptions(users,u=>u.id,u=>u.name)+'</select></label>',async d=>{d.teacherId=Number(d.teacherId);await api('/courses','POST',d);toast('Course created.');await navigate('courses')})}catch(e){toast(e.message,true)}});
 onRows((a,id)=>a==='enroll'?rosterModal(id):navigate('reports'));
}
async function rosterModal(id){
 try{
  let c=(await api('/courses')).find(c=>c.id===id),options=(await api('/enrollment-options')).filter(s=>!c.students.some(x=>x.id===s.id));
  openModal(c.code+' · Enrolled students','<form id="enroll-form"><label>Add student<select name="studentId" required><option value="">Choose student</option>'+selectOptions(options,s=>s.id,s=>s.rollNumber+' — '+s.name)+'</select></label><button class="primary" type="submit">Enroll student</button></form><div style="margin-top:20px">'+table(['Student','Roll no.',''],c.students.map(s=>[esc(s.name),esc(s.rollNumber),'<button class="danger" data-remove="'+s.id+'">Remove</button>']))+'</div>');
  $('#enroll-form').onsubmit=async e=>{e.preventDefault();try{await api('/courses/'+id+'/students','POST',{studentId:Number(e.target.studentId.value)});toast('Student enrolled.');await rosterModal(id);await coursesPage()}catch(err){toast(err.message,true)}};
  modal.querySelectorAll('[data-remove]').forEach(b=>b.onclick=async()=>{if(!confirm('Remove student from future sessions? Historical attendance is preserved.'))return;try{await api('/courses/'+id+'/students/'+b.dataset.remove,'DELETE');toast('Student removed.');await rosterModal(id);await coursesPage()}catch(e){toast(e.message,true)}})
 }catch(e){toast(e.message,true)}
}
async function sessionsPage(){
 let rows=await api('/sessions');courseCache=await api('/courses');
 content.innerHTML=title(staff()?'Attendance sessions':'My attendance','Review sessions by course, date or status.',staff()?btn('＋ New session','new-session',true):btn('QR check-in','scan',true))+
 panel('<div class="filters"><label>Course<select id="session-course">'+courseSelect(courseCache,null,true)+'</select></label><label>Date<input type="date" id="session-date"></label><label>Status<select id="session-status"><option value="">All</option><option value="open">Open</option><option value="closed">Closed</option></select></label><button id="clear">Clear</button></div><div id="session-table"></div>');
 const render=()=>{$('#session-table').innerHTML=sessionTable(rows.filter(s=>(!$('#session-course').value||String(s.courseId)===$('#session-course').value)&&(!$('#session-date').value||s.date===$('#session-date').value)&&(!$('#session-status').value||(s.closed?'closed':'open')===$('#session-status').value)))};
 ['session-course','session-date','session-status'].forEach(id=>$('#'+id).onchange=render);bind('clear',()=>{['session-course','session-date','session-status'].forEach(id=>$('#'+id).value='');render()});render();
 bind('new-session',newSession);bind('scan',()=>navigate('checkin'));onRows((a,id)=>navigate('records',id));
}
async function newSession(){
 try{let cs=await api('/courses');if(!cs.length)throw new Error('Create a course and enroll students first.');
 openForm('Create attendance session','<label>Course<select name="courseId" required>'+courseSelect(cs)+'</select></label><label>Date<input type="date" name="date" value="'+today()+'" max="'+today()+'" required></label><label>Topic / lecture<input name="topic" maxlength="100" placeholder="e.g. Java collections" required></label>',async d=>{d.courseId=Number(d.courseId);let s=await api('/sessions','POST',d);toast('Session created.');await navigate('records',s.id)},'Create session');
 }catch(e){toast(e.message,true)}
}
async function recordsPage(){
 let id=sessionId,s=(await api('/sessions')).find(s=>s.id===id);if(!s)throw new Error('Session not found.');
 let rows=await api('/sessions/'+id+'/records');
 let buttons=btn('← Back','back')+(staff()&&!s.closed?btn('Generate QR','gen-qr',true)+btn('Close session','close-session'):'');
 content.innerHTML=title(s.courseCode+' · '+s.topic,date(s.date)+' · '+(s.closed?'Closed session':'Open session'),buttons)+
 '<div class="stats">'+stat('Present',s.present,'Checked in','✓')+stat('Late',s.late,'Counted as attended','◷')+stat('Absent',s.absent,'Not attended','×')+stat('Unmarked',s.unmarked,'Awaiting attendance','—')+'</div>'+
 panel('<div class="panel-header"><h3>'+ (staff()?'Student roster':'My attendance record')+'</h3>'+(staff()?btn('Save changes','save-marks',true):'')+'</div>'+
 (staff()?'<div class="filters"><label>Search student<input id="record-search" placeholder="Name or roll number"></label>'+(!s.closed?'<button id="all-present">Mark all present</button>':'')+'</div>':'')+
 table(['Student','Roll number','Status','Method','Marked at'],rows.map(r=>[esc(r.name),esc(r.rollNumber),staff()?'<select class="record-select" data-student="'+r.studentId+'">'+selectOptions(s.closed?['PRESENT','LATE','ABSENT']:['UNMARKED','PRESENT','LATE','ABSENT'],x=>x,x=>x,r.status)+'</select>':badge(r.status),esc(r.source==='NONE'?'—':r.source),esc(r.markedAt?new Date(r.markedAt).toLocaleString('en-IN'):'—')]))+
 (staff()?'<p class="muted" style="margin-top:12px">Manual corrections are allowed after closing. Closing marks all remaining unmarked students absent.</p>':''));
 bind('back',()=>navigate('sessions'));bind('all-present',()=>document.querySelectorAll('.record-select').forEach(el=>{if(!el.closest('tr').hidden)el.value='PRESENT'}));
 if($('#record-search'))$('#record-search').oninput=e=>{const q=e.target.value.toLowerCase();content.querySelectorAll('tbody tr').forEach(r=>r.hidden=!r.textContent.toLowerCase().includes(q))};
 bind('save-marks',async()=>{let b=$('#save-marks');b.disabled=true;try{let marks=[...document.querySelectorAll('.record-select')].map(el=>({studentId:Number(el.dataset.student),status:el.value}));await api('/sessions/'+id+'/records','PUT',{marks});toast('Attendance saved.');await navigate('records',id)}catch(e){toast(e.message,true)}finally{b.disabled=false}});
 bind('close-session',async()=>{if(!confirm('Close this session? Any unsaved changes will be lost. Unmarked students become absent.'))return;try{await api('/sessions/'+id+'/close','POST');toast('Session closed.');await navigate('records',id)}catch(e){toast(e.message,true)}});
 bind('gen-qr',()=>{openForm('Generate attendance QR','<label>Valid for (minutes)<input type="number" name="minutes" value="5" min="1" max="30" required></label><p class="muted">A new QR expires the previous one. Available for today’s open sessions.</p>',async d=>{
   let qr=await api('/sessions/'+id+'/qr','POST',{minutes:Number(d.minutes)});setTimeout(()=>openModal('Student check-in QR','<div class="qr-box"><img alt="Attendance QR code" src="'+esc(qr.image)+'"><p>Expires: '+esc(new Date(qr.expiresAt).toLocaleTimeString('en-IN'))+'</p><div class="qr-code">'+esc(qr.token)+'</div><p class="muted">Students can photograph this code, upload the image, or enter the code shown above.</p><a download="attendance-qr.png" href="'+esc(qr.image)+'">Download QR image</a></div>'),0)
 },'Generate QR')});
}
function checkinPage(){
 content.innerHTML=title('QR check-in','Mark your own attendance using a valid classroom code.')+
 '<div class="checkin">'+panel('<h3>Scan or upload a QR image</h3><p>Take a clear photo of your teacher’s QR code or choose a saved QR image. Your browser may offer the camera on mobile.</p><form id="image-form"><label>QR image<input type="file" name="image" accept="image/*" capture="environment" required></label><button type="submit" class="primary">Read QR & check in</button></form>')+
 '<div class="or">OR</div>'+panel('<h3>Enter attendance code</h3><p>Ask your teacher for the code displayed beneath the QR image.</p><form id="code-form"><label>Attendance code<input name="token" maxlength="100" placeholder="Paste the code here" required></label><button class="primary" type="submit">Confirm attendance</button></form>')+'</div>';
 for(let [id,path,isImage] of [['image-form','/checkin/image',true],['code-form','/checkin',false]])$('#'+id).onsubmit=async e=>{e.preventDefault();let b=e.target.querySelector('button');b.disabled=true;try{let d=new FormData(e.target);let s=await api(path,'POST',isImage?d:{token:d.get('token')});toast('Attendance marked for '+s.courseCode+'!');navigate('records',s.id)}catch(e){toast(e.message,true)}finally{b.disabled=false}};
}
async function reportsPage(){
 courseCache=await api('/courses');
 content.innerHTML=title('Attendance reports','Review completed attendance sessions and identify low attendance.',btn('↓ Export CSV','export'))+
 panel('<div class="filters"><label>Course<select id="report-course">'+courseSelect(courseCache,null,true)+'</select></label><label>From<input type="date" id="report-from"></label><label>To<input type="date" id="report-to"></label><label>Search<input id="report-search" placeholder="Name or roll number"></label><button id="apply-report" class="primary">Apply filters</button></div><div id="report-table"></div>')+'<p class="muted">Present and Late count as attended. Report percentages use closed sessions. Below 75% is flagged as low attendance.</p>';
 const filtered=()=>{let q=$('#report-search').value.toLowerCase();return reportRows.filter(r=>(r.name+' '+r.rollNumber).toLowerCase().includes(q))};
 const render=()=>{$('#report-table').innerHTML=table(['Course','Student','Sessions','Present','Late','Absent','Attendance','Status'],filtered().map(r=>[esc(r.courseCode),'<strong>'+esc(r.name)+'</strong><small>'+esc(r.rollNumber)+'</small>',r.total,r.present,r.late,r.absent,esc(r.percentage)+'%',r.percentage<75?badge('Low','low'):badge('On track','present')]))};
 const refresh=async()=>{let q=new URLSearchParams();for(let [k,id] of [['courseId','report-course'],['from','report-from'],['to','report-to']])if($('#'+id).value)q.set(k,$('#'+id).value);try{reportRows=await api('/reports?'+q.toString());render()}catch(e){toast(e.message,true)}};
 bind('apply-report',refresh);$('#report-search').oninput=render;bind('export',()=>{let csv=[['Course','Student','Roll number','Sessions','Present','Late','Absent','Attendance %'],...filtered().map(r=>[r.courseCode,r.name,r.rollNumber,r.total,r.present,r.late,r.absent,r.percentage])].map(row=>row.map(x=>{let s=String(x??'');if(/^[\s]*[=+@-]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"'}).join(',')).join('\r\n');let url=URL.createObjectURL(new Blob([csv],{type:'text/csv;charset=utf-8'})),a=document.createElement('a');a.href=url;a.download='attendance-report.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);toast('Report exported.')});await refresh();
}
async function usersPage(){
 let users=await api('/users');
 content.innerHTML=title('Users','Create and manage student, teacher and admin accounts.',btn('＋ Add user','add-user',true))+
 panel('<div class="filters"><label>Search<input id="user-search" placeholder="Name, email or roll number"></label><label>Role<select id="user-role"><option value="">All roles</option><option>ADMIN</option><option>TEACHER</option><option>STUDENT</option></select></label></div><div id="user-table"></div>');
 const render=()=>{let q=$('#user-search').value.toLowerCase(),role=$('#user-role').value;$('#user-table').innerHTML=table(['Name / email','Role','Roll number','Status',''],users.filter(u=>(!role||u.role===role)&&(u.name+' '+u.email+' '+(u.rollNumber||'')).toLowerCase().includes(q)).map(u=>['<strong>'+esc(u.name)+'</strong><small>'+esc(u.email)+'</small>',badge(u.role),esc(u.rollNumber||'—'),badge(u.active?'Active':'Inactive'),'<button data-action="edit" data-id="'+u.id+'">Edit</button>']))};
 $('#user-search').oninput=render;$('#user-role').onchange=render;render();
 bind('add-user',()=>openForm('Add user','<label>Full name<input name="name" maxlength="100" required></label><label>Email<input type="email" name="email" maxlength="160" required></label><label>Temporary password<input type="password" name="password" minlength="8" maxlength="72" required></label><label>Role<select name="role"><option>STUDENT</option><option>TEACHER</option><option>ADMIN</option></select></label><label>Roll number (students only)<input name="rollNumber" maxlength="40"></label>',async d=>{await api('/users','POST',d);toast('User created.');await navigate('users')}));
 onRows((a,id)=>{let u=users.find(x=>x.id===id);openForm('Edit '+u.name,'<label>Full name<input name="name" value="'+esc(u.name)+'" maxlength="100" required></label><label>Roll number<input name="rollNumber" value="'+esc(u.rollNumber||'')+'" maxlength="40" '+(u.role!=='STUDENT'?'disabled':'required')+'></label><label>Reset password (optional)<input name="password" type="password" minlength="8" maxlength="72"></label><label>Status<select name="active"><option value="true" '+(u.active?'selected':'')+'>Active</option><option value="false" '+(!u.active?'selected':'')+'>Inactive</option></select></label>',async d=>{d.active=d.active==='true';if(!d.password)delete d.password;await api('/users/'+id,'PUT',d);toast('User updated.');await navigate('users')})});
}
start();
