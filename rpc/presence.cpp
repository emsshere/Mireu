#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"
#include <jni.h>
#include <memory>
#include <cmath>
#include <algorithm>
#include <string>

namespace {
// Access and callbacks run exclusively on Android's main looper.
using Client = discordpp::Client;
using Result = discordpp::ClientResult;
std::unique_ptr<Client> client;
uint64_t session=0, generation=0, pinned=0;
std::string refresh, account;
bool failed=false, connecting=false, dirty=false, refreshing=false, mismatch=false;
int result=0;
// A superseded response may still instruct the client to wait. Never shorten
// that deadline when several callbacks arrive in the same RunCallbacks().
jlong retryMillis=0, limitedMillis=0;
int classify(const Result& r){
    if(r.Successful())return 1;
    const bool limited=static_cast<int>(r.Status())==429;
    const double seconds=r.RetryAfter();
    const jlong wait=seconds>0 ? static_cast<jlong>(std::ceil(std::min(seconds,9.0e15)*1000.0)) : 0;
    if(limited)limitedMillis=std::max(limitedMillis,wait>0?wait:jlong(2000));
    else if(r.Retryable())retryMillis=std::max(retryMillis,wait);
    if(limited)return -3;
    if(r.Retryable())return -1;
    const int status=static_cast<int>(r.Status());
    if(status==401 || status==403)return -4;
    return -2;
}

std::string bytes(JNIEnv* e, jbyteArray a){
    std::string s(e->GetArrayLength(a),' ');
    if(!s.empty()) e->GetByteArrayRegion(a,0,s.size(),reinterpret_cast<jbyte*>(s.data()));
    return s;
}
bool verified(){
    if(!client || failed || !connecting || client->GetStatus()!=Client::Status::Ready) return false;
    auto user=client->GetCurrentUserV2();
    if(!user || !user->Id()) return false;
    if(pinned && pinned!=user->Id()){mismatch=failed=true;return false;}
    if(account.empty()){
        pinned=user->Id();
        account="@"+std::string(user->Username())+" ("+std::to_string(pinned)+")";
    }
    return true;
}
void reset(){
    ++session; ++generation;
    if(pinned && verified()) client->ClearRichPresence();
    if(client && connecting) client->Disconnect();
    client.reset();
    refresh.clear();account.clear();pinned=0;
    failed=connecting=dirty=refreshing=mismatch=false;result=0;
}
// Authentication retries are separate from presence throttling.
jlong authWait=0;
void authFailure(const Result& r){
    failed=true;
    if(!r.Retryable()){authWait=-1;return;}
    double seconds=r.RetryAfter();
    authWait=seconds>0?static_cast<jlong>(std::ceil(std::min(seconds,9.0e15)*1000.0)):0;
}
auto exchange(uint64_t ticket){
    return [ticket](Result r, std::string access, std::string next,
                    discordpp::AuthorizationTokenType type,int32_t,std::string){
        if(ticket!=session || failed) return;
        refreshing=false;
        if(!r.Successful()){authFailure(r);return;}
        if(access.empty()){failed=true;authWait=-1;return;}
        if(!next.empty()){refresh=next;dirty=true;}
        client->UpdateToken(type,access,[ticket](Result update){
            if(ticket!=session || failed) return;
            if(!update.Successful()){authFailure(update);return;}
            if(!connecting){connecting=true;client->Connect();}
        });
    };
}
void renew(uint64_t app){
    if(refreshing || failed) return;
    if(refresh.empty()){failed=true;return;}
    refreshing=true;
    client->RefreshToken(app,refresh,exchange(session));
}
void prepare(uint64_t app){
    authWait=0;
    reset();
    auto ticket=session;
    client=std::make_unique<Client>();
    client->SetTokenExpirationCallback([ticket,app](){
        if(ticket==session) renew(app);
    });
}
}
extern "C" JNIEXPORT void JNICALL Java_app_presence_Bridge_restore(
    JNIEnv* env,jclass,jlong app,jlong expected,jbyteArray token){
    prepare(app);
    pinned=static_cast<uint64_t>(expected);
    if(!pinned){failed=true;return;}
    refresh=bytes(env,token);
    renew(app);
}
extern "C" JNIEXPORT jlong JNICALL Java_app_presence_Bridge_authDelay(JNIEnv*,jclass){
    return authWait;
}
extern "C" JNIEXPORT jlong JNICALL Java_app_presence_Bridge_savedId(JNIEnv*,jclass){
    return mismatch?0:static_cast<jlong>(pinned);
}
// New grants wait for a verified identity. Rotations keep the previously verified ID.
extern "C" JNIEXPORT jbyteArray JNICALL Java_app_presence_Bridge_rotated(JNIEnv* env,jclass){
    if(!dirty || !pinned || mismatch) return nullptr;
    auto out=env->NewByteArray(refresh.size());
    if(out){
        env->SetByteArrayRegion(out,0,refresh.size(),reinterpret_cast<const jbyte*>(refresh.data()));
        dirty=false;
    }
    return out;
}
extern "C" JNIEXPORT void JNICALL Java_app_presence_Bridge_login(JNIEnv*,jclass,jlong app){
    prepare(app);
    auto ticket=session;
    auto verifier=client->CreateAuthorizationCodeVerifier();
    discordpp::AuthorizationArgs args{};
    args.SetClientId(app);
    args.SetScopes(Client::GetDefaultPresenceScopes());
    args.SetCodeChallenge(verifier.Challenge());
    client->Authorize(args,[ticket,app,verifier](auto r,auto code,auto uri){
        if(ticket!=session || failed) return;
        if(!r.Successful()){failed=true;return;}
        client->GetToken(app,code,verifier.Verifier(),uri,exchange(ticket));
    });
}
extern "C" JNIEXPORT void JNICALL Java_app_presence_Bridge_logout(JNIEnv*,jclass){reset();}
extern "C" JNIEXPORT jstring JNICALL Java_app_presence_Bridge_avatarUrl(JNIEnv* env,jclass){
    if(!verified())return nullptr;
    auto user=client->GetCurrentUserV2();
    if(!user || user->Id()!=pinned)return nullptr;
    using Format=discordpp::UserHandle::AvatarType;
    std::string url(user->AvatarUrl(Format::Png,Format::Png));
    return env->NewStringUTF(url.c_str());
}
extern "C" JNIEXPORT jstring JNICALL Java_app_presence_Bridge_identity(JNIEnv* env,jclass){
    if(verified()) return env->NewStringUTF(account.c_str());
    if(mismatch) return env->NewStringUTF("!");
    return failed?nullptr:env->NewStringUTF("");
}
extern "C" JNIEXPORT void JNICALL Java_app_presence_Bridge_publish(
    JNIEnv* env,jclass,jobjectArray data,jint type,jlong start,jlong end){
    auto seq=++generation;
    constexpr int fieldCount=10; // RpcProfile.FIELD_COUNT, including small image and hover text.
    if(!verified() || !data || env->GetArrayLength(data)!=fieldCount){result=-1;return;}
    result=0;
    std::string fields[fieldCount];
    for(int i=0;i<fieldCount;++i){
        auto part=static_cast<jbyteArray>(env->GetObjectArrayElement(data,i));
        if(!part){result=-1;return;}
        fields[i]=bytes(env,part);
        env->DeleteLocalRef(part);
    }
    discordpp::Activity activity;
    using Type=discordpp::ActivityTypes;
    activity.SetType(type==1?Type::Playing:type==2?Type::Listening:type==3?Type::Competing:Type::Watching);
    activity.SetName(fields[0]);
    if(!fields[1].empty()) activity.SetDetails(fields[1]);
    if(!fields[2].empty()) activity.SetState(fields[2]);
    const auto& url=fields[3];
    const auto& badge=fields[8];
    if(!url.empty() || !badge.empty()){
        discordpp::ActivityAssets assets;
        if(!url.empty()){
            assets.SetLargeImage(url);
            assets.SetLargeText(fields[type==1?0:1]);
        }
        if(!badge.empty()){
            assets.SetSmallImage(badge);
            assets.SetSmallText(fields[9]);
        }
        activity.SetAssets(assets);
    }
    for(int i=4;i<=6;i+=2){
        if(fields[i].empty() || fields[i+1].empty())continue;
        discordpp::ActivityButton button;
        button.SetLabel(fields[i]);
        button.SetUrl(fields[i+1]);
        activity.AddButton(button);
    }
    if(start>0){
        discordpp::ActivityTimestamps times;
        times.SetStart(start);
        if(end>start) times.SetEnd(end);
        activity.SetTimestamps(times);
    }
    client->UpdateRichPresence(activity,[seq](Result r){
        int outcome=classify(r);
        if(seq==generation)result=outcome;
    });
}
extern "C" JNIEXPORT jlong JNICALL Java_app_presence_Bridge_takeWait(JNIEnv*,jclass,jboolean limited){
    jlong& value=limited?limitedMillis:retryMillis;
    jlong out=value;value=0;return out;
}
extern "C" JNIEXPORT jint JNICALL Java_app_presence_Bridge_pump(JNIEnv*,jclass){
    discordpp::RunCallbacks();
    int value=result;result=0;return value;
}
extern "C" JNIEXPORT void JNICALL Java_app_presence_Bridge_remove(JNIEnv*,jclass){
    ++generation;result=0;
    if(verified()) client->ClearRichPresence();
}
