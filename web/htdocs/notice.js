'use strict';
// 읽기 전용 모드(was 의 READ_ONLY=true)일 때 화면 맨 위에 안내를 띄운다. 켜지거나 꺼지면 1분 안에 반영한다
(() => {
 const banner=document.createElement('div');
 banner.className='notice-banner';banner.setAttribute('role','status');banner.hidden=true;
 document.body.prepend(banner);
 // 같이 위에 붙는 메뉴가 배너에 가리지 않게 배너 높이를 알려 준다
 const fit=()=>document.documentElement.style.setProperty('--notice-height',banner.offsetHeight+'px');
 window.addEventListener('resize',fit);
 async function check(){
  try{
   const res=await fetch('/api/status',{cache:'no-store'});if(!res.ok)return;
   const status=await res.json();banner.textContent=status.message||'';banner.hidden=!status.readOnly;fit();
  }catch(e){/* 연결 오류는 각 화면이 안내한다. 마지막 상태를 그대로 둔다 */}
 }
 check();setInterval(check,60000);
})();
