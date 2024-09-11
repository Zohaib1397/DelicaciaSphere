//
//  FoodDetailScreen.swift
//  DelicaciaSphere
//
//  Created by Zohaib Ahmed on 8/17/24.
//

import SwiftUI

struct FoodDetailScreen: View {
    //Items from parent
    var size: CGSize
    var safeArea: EdgeInsets
    //Food item to be displayed
    var foodItem: Food
    
    /*----------------------------------------
     ---------States to be changed -----------
     -----------------------------------------*/
    @State var desiredSize: ProductSize = ProductSize.Mini
    @State var drinkSize: BeverageSize = BeverageSize.medium
    
    //Drink index
    @State var selectedIndex: Int? = 4
    
    //Top bar offset
    @State private var offsetY: CGFloat = 0
    
    //States of previous screen
    @Binding var showDetailScreen: Bool
    
    //For Transition Animation from previous screen
    var imageTransition: Namespace.ID
    
    var body: some View {
        ScrollViewReader{ scrollProxy in
            ScrollView(.vertical, showsIndicators: false){
                VStack(spacing: 0){
                    HeaderView()
                        .zIndex(1000)
                    
                    
                    ScrollView {
                        VStack(alignment: .leading, spacing: 10){
                            
                            //Description
                            Text(foodItem.description)
                                .font(.system(size: 17, design: .rounded))
                                .foregroundStyle(.secondary)
                            
                            //Properties Row
                            ProductPropertyRow(preparationTime: "10-20 min", deliveryCost: "Free Delivery", rating: "4.7", totalRatings: "10 Reviews")
                            

                            SectionTitleWithInfo("Select your desired size:", message: "Mini = 10 inch \nSmall = 12 inch\nMedium = 14 inch\nLarge = 16 inch\nX-Large = 18 inch")
                            
                            Picker("ProductSize", selection: $desiredSize){
                                ForEach(ProductSize.allCases, id: \.self){size in
                                    Text("\(size)")
                                }
                            }
                            .pickerStyle(SegmentedPickerStyle())
                            
                            //Calories section not to be added according to design
        //                    ZStack{
        //                        HStack{
        //                            Spacer()
        //                            Properties_SubView(property: foodItem.kcal, type: "kcal")
        //                            Spacer()
        //                            Divider().frame(height: 30)
        //                            Spacer()
        //                            Properties_SubView(property: foodItem.proteins, type: "proteins")
        //                            Spacer()
        //                            Divider().frame(height: 30)
        //                            Spacer()
        //                            Properties_SubView(property: foodItem.fats, type: "fats")
        //                            Spacer()
        //                            Divider().frame(height: 30)
        //                            Spacer()
        //                            Properties_SubView(property: foodItem.carbo, type: "carbo")
        //                            Spacer()
        //                        }
        //                    }
        //                    .background(.white)
        //                    .clipShape(.rect(cornerRadius: 20))
                            
                            SectionTitleWithInfo("Choose ingredients:", message: "Ingredients are building block of \nyour food item")
                            
                            
                            HStack(spacing: 10){
                                CategoryCard(image: "tomato", text: "Tomato")
                                CategoryCard(image: "pepper", text: "Pepper")
                                CategoryCard(image: "onion", text: "Onion")
                                CategoryCard(image: "olives", text: "Olive")
                                CategoryCard(image: "broccoli", text: "Broccoli")
                            }
                            
                            SectionTitleWithInfo("Choose toppings:", message: "Toppings are extras")
                            
                            
                            HStack(spacing: 10){
                                CategoryCard(image: "pepperoni", text: "Pepperoni")
                                CategoryCard(image: "cheese", text: "Cheese")
                                CategoryCard(image: "sausage", text: "Sausage")
                                CategoryCard(image: "mushrooms", text: "Mushrooms")
                                CategoryCard(image: "chicken_pieces", text: "Chicken")
                            }
                            
                            SectionTitle("Select your drink/s:")
                            DrinkSelector(selectedIndex: $selectedIndex)
                            //Negative padding as the drink selector includes the built-in padding
                                .padding(.vertical, -10)
                            
                            Picker("Drink Size", selection: $drinkSize){
                                ForEach(BeverageSize.allCases, id: \.self){ size in
                                    Text("\(size.rawValue, specifier: "%.1f")ML")
                                }
                            }
                            .pickerStyle(SegmentedPickerStyle())
                            Rectangle()
                                .fill(Color(.white.opacity(0)))
                                .frame(height: 100)
                                
                        }
                        .padding(.horizontal)
                        
                    }
                    
                    .scrollIndicators(.hidden)
                        
                }
                .background(
                    Circle()
                        .fill(Color(.systemBackground))
                        .frame(width: 1131, height: 1396)
                        .offset(x: -213, y: 160)
                        
                )
                .id("SCROLLVIEW")
                .background{
                    ScrollDetector{ offset in
                        offsetY = -offset
                    } onDragggingEnd: { offset, velocity in
                        let headerHeight = (size.height * 0.45) + safeArea.top
                        let minimumHeaderHeight = 70 + safeArea.top
                        
                        let targetEnd = offset + (velocity * 45)
                        if targetEnd < (headerHeight - minimumHeaderHeight) && targetEnd > 0 {
                            withAnimation(.interactiveSpring(response: 0.55, dampingFraction: 0.65, blendDuration: 0.65)) {
                                scrollProxy.scrollTo("SCROLLVIEW" , anchor: .top)
                            }
                        }
                    }
                    
                }
            }
        }
        .overlay(alignment: .top){
            // Top Row Back Button + Heart Button
            HStack(alignment: .top){
                CircularIconButton(label: "back", image: "chevron.left",size: .regular, action: {
                        withAnimation{showDetailScreen.toggle()}
                })
                
                Spacer()
                
                //Custom circular button animated Heart
                Circle()
                    .frame(width: 34, height: 34)
                    .foregroundStyle(Color(.accent).opacity(0.15))
                    .overlay{
                        AnimatedHeart(size: 15)
                    }
            }
            .padding(.top, safeArea.top)
            .padding(.horizontal, 15)
            .zIndex(1)
        }
        
        .overlay(alignment: .bottom) {
            HStack{
                Circle()
                    .frame(width: 55, height: 55)
                    .foregroundStyle(.white)
                    .overlay{
                        Image(systemName: "cart")
                            .font(.system(size: 24))
                    }
                Button{
                    
                } label :{
                    Text("$\(foodItem.price, specifier: "%.2f") - Buy Now")
                        .font(.system(.title3, design: .rounded))
                        .fontWeight(.semibold)
                        .frame(maxWidth: .infinity)
                }
                .tint(.green)
                .controlSize(.extraLarge)
                .buttonStyle(.borderedProminent)
            }
            .shadow(color: Color(.white), radius: 30)
            .padding(.horizontal)
            //vertical padding on the bottom for smaller phones having touch Id
            .padding(.vertical, safeArea.bottom != 0 ? 0 : 10)
            .background(Color.white.blur(radius: 30))
        }
    }
    
    @ViewBuilder
    func HeaderView() -> some View{
        let headerHeight = (size.height * 0.45) + safeArea.top
        let minimumHeaderHeight = 70 + safeArea.top
        
        let progress = max(min(-offsetY / (headerHeight - minimumHeaderHeight), 1), 0)
        GeometryReader{ _ in
            ZStack{
                Rectangle()
                    .fill(.white.opacity(progress).gradient)
                    .blur(radius: progress * 15)
                
                VStack(spacing: 15){
                    GeometryReader{
                        let rect = $0.frame(in: .global)
                        let halfScaledHeight = (rect.height * 0.3) * 0.5
                        let midY = rect.midY
                        let bottomPadding: CGFloat = 15
                        let resizedOffsetY = (midY - (minimumHeaderHeight - halfScaledHeight - bottomPadding))
                        
                        VStack(alignment: .center){
                            Rectangle()
                                .fill(.white.opacity(0))
                                .frame(height: 50)
                            HStack {
                                Spacer()
                                Image(foodItem.image)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: rect.width/1.5, height: rect.height/1.2)
                                    .shadow(radius: 25, y: 7)
                                    .matchedGeometryEffect(id: foodItem.id, in: imageTransition)
                                    
                                Spacer()
                            }
                            .scaleEffect(1 - (progress * 0.8), anchor: .leading)
                            .offset(x: -(rect.minX - 60) * progress, y: -resizedOffsetY * progress - 30)
                            .overlay{
                                Image(foodItem.image)
                                    .resizable()
                                    .scaledToFit()
                                    .frame(maxWidth: 265)
                                    .shadow(radius: 25, y: 7)
                                    .offset(x: -280 - (progress * 200), y: -50)
                                Image(foodItem.image)
                                    .resizable()
                                    .scaledToFit()
                                    .frame(maxWidth: 265)
                                    .shadow(radius: 25, y: 7)
                                    .offset(x: 280 + (progress * 200), y: -50)
                            }
                            .zIndex(0)
                        }
                    }
                    .frame(width: size.width, height: headerHeight * 0.7)
                    //Title
                    HStack(alignment: .bottom) {
                        Text(foodItem.name)
                            .font(.system(size: 28, design: .rounded))
                        if progress <= 0.0
                        {Image(systemName: "chevron.down")
                                .font(.system(size: 17, design: .rounded))
                            .padding(.bottom, 5)}
                        Spacer()
                        
                    }
                    .fontWeight(.heavy)
                    .scaleEffect(1 - (progress * 0.30))
                    .offset(x: progress * 65, y: -15.5 * progress)
                    .padding(.horizontal)
                }
                .padding(.top, safeArea.top)
                .padding(.bottom, 15)
            }
            .frame(height: (headerHeight + offsetY) < minimumHeaderHeight ? minimumHeaderHeight : (headerHeight + offsetY), alignment: .bottom)
            //Sticking to the top
            .offset(y: -offsetY)
        }
        .frame(height: headerHeight)
        
    }
}

#Preview {
    @Previewable @Namespace var testing
    FoodDetailScreen(size: CGSize(width: 191, height: 360), safeArea: EdgeInsets(top: 30, leading: 30, bottom: 30, trailing: 30), foodItem: foodList.first!, showDetailScreen: .constant(true), imageTransition: testing)
}

//struct Properties_SubView: View{
//    var property: Double
//    var type: String
//    var body: some View{
//        VStack(spacing: 0){
//            Text("\(property, specifier: "%.1f")")
//                .font(.system(.callout))
//                .fontWeight(.semibold)
//            Text(type)
//                .font(.system(.callout))
//                .foregroundStyle(Color(.systemGray))
//        }
//        .padding(.vertical, 10)
//    }
//}

