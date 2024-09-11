//
//  Home.swift
//  DelicaciaSphere
//
//  Created by Zohaib Ahmed on 9/10/24.
//

import SwiftUI

struct Home: View {
    var size: CGSize
    var safeArea: EdgeInsets
    var foodItem: Food = foodList[1]
    
    @State private var offsetY: CGFloat = 0
    
    @Namespace var imageTransition
    
    @State var desiredSize: ProductSize = ProductSize.Mini
    @State var selectedIndex: Int? = 4
    
    @State var selectedItem = 0
    @State var selectedDrink: Int? = 0
    
    var body: some View {
        ScrollViewReader{ scrollProxy in
            ScrollView(.vertical, showsIndicators: false){
                VStack(spacing: 0){
//                    HeaderView()
//                        .zIndex(1000)
                    
                    
                    ScrollView {
                        VStack(alignment: .leading, spacing: 10){
                            
                            //Description
                            Text(foodItem.description)
                                .font(.system(size: 17, design: .rounded))
                                .foregroundStyle(.secondary)
                            
                            //Properties Row
                            ProductPropertyRow(preparationTime: "10-20 min", deliveryCost: "Free Delivery", rating: "4.7", totalRatings: "10 Reviews")
                            

                            SectionTitleWithInfo("Select your desired size:", message: "Mini = 10 inch \nSmall = 12 inch\nMedium = 14 inch\nLarge = 16 inch\nX-Large = 18 inch")
                            
                            Picker("Testing", selection: $desiredSize){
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
                            Rectangle()
                                .fill(Color(.white.opacity(0)))
                                .frame(height: 100)
                                
                        }
                        
                    }
                    .scrollIndicators(.hidden)
                        
                }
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
    }
    
    
}

#Preview {
    ContentView()
}
